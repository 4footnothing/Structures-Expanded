package fourfootnothing.structuresexpanded.boss.copperca;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import java.util.LinkedHashMap;
import java.nio.ByteBuffer;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.network.RegistryByteBuf;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import fourfootnothing.structuresexpanded.boss.ParticleBatch;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BundleS2CPacket;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Shared effects for the Copperca fight: display entities, sounds, batched particles and small helpers.
public final class CoppercaDisplays {

    private CoppercaDisplays() {
    }

    public static final int COPPER = 0xB87333;
    public static final DustParticleEffect COPPER_DUST = dust(COPPER, 1.0F);
    public static final DustParticleEffect WHITE_DUST = dust(0xFFFFFF, 0.9F);

    // Static warning visuals (lines/outlines/wall) redraw every this many ticks. Was 2; raise to cut particles.
    public static final int STATIC_FX_INTERVAL = 4;

    // Vanilla particle send range (same as ServerWorld.spawnParticles).
    private static final double PARTICLE_RANGE = 32.0;
    private static final double FORCED_PARTICLE_RANGE = 512.0;
    // Client limit per bundle is 4096 packets.
    private static final int MAX_BUNDLE = 4000;
    private static final int MAX_BATCH = 8192; // particles in one ParticleBatch (kept well under the 1 MiB payload limit)

    private static final Quaternionf NO_ROTATION = new Quaternionf();

    // Every tag used on fight displays, and the displays currently in use (for the orphan sweep).
    private static final Set<String> TAGS = new HashSet<>();
    private static final Set<UUID> live = new HashSet<>();

    private record QueuedParticle(ParticleEffect effect, boolean force, double x, double y, double z, float dx, float dy, float dz, float speed, int count) {
        ParticleS2CPacket packet() {
            return new ParticleS2CPacket(effect, force, false, x, y, z, dx, dy, dz, speed, count);
        }
    }

    // Particles of one kind (same effect, same force) in a batch: equal effects encode to the same bytes, even when made separately (dust(...)).
    private record Kind(ByteBuffer effect, boolean force) {
    }

    private static final Map<ServerWorld, List<QueuedParticle>> particles = new IdentityHashMap<>();
    private static final Map<String, RegistryEntry<SoundEvent>> sounds = new HashMap<>();

    // ---------- display entities ----------

    // Block display with a custom transformation.
    public static UUID summonBlock(ServerWorld world, Vec3d pos, BlockState state, String tag, AffineTransformation transform, int teleportTicks) {
        DisplayEntity.BlockDisplayEntity display = new DisplayEntity.BlockDisplayEntity(EntityType.BLOCK_DISPLAY, world);
        display.setBlockState(state);
        return spawn(world, display, pos, tag, transform, teleportTicks);
    }

    // Block display scaled and offset (no spin).
    public static UUID summonBlock(ServerWorld world, Vec3d pos, BlockState state, String tag, float[] scale, float[] translation) {
        return summonBlock(world, pos, state, tag, transform(scale, translation, 0.0), 1);
    }

    // Item display of a block item; centred on its position so it spins around its middle.
    public static UUID summonItem(ServerWorld world, Vec3d pos, Item item, String tag, float size) {
        DisplayEntity.ItemDisplayEntity display = new DisplayEntity.ItemDisplayEntity(EntityType.ITEM_DISPLAY, world);
        display.setItemStack(new ItemStack(item));
        return spawn(world, display, pos, tag, transform(cube(size), NO_OFFSET, 0.0), 1);
    }

    // Item display with a custom transformation (item models are centred on the position).
    public static UUID summonItem(ServerWorld world, Vec3d pos, ItemStack stack, String tag, AffineTransformation transform, int teleportTicks) {
        DisplayEntity.ItemDisplayEntity display = new DisplayEntity.ItemDisplayEntity(EntityType.ITEM_DISPLAY, world);
        display.setItemStack(stack);
        return spawn(world, display, pos, tag, transform, teleportTicks);
    }

    // Lightning rod centred on pos with its tip pointing along direction.
    public static UUID summonRod(ServerWorld world, Vec3d pos, Vec3d direction, String tag) {
        return summonBlock(world, pos, Blocks.LIGHTNING_ROD.getDefaultState(), tag, rodTransform(direction, 1.0F), 1);
    }

    private static boolean glows(DisplayEntity display) {
        return display instanceof DisplayEntity.BlockDisplayEntity block ? block.getBlockState().getLuminance() > 0
                : display instanceof DisplayEntity.ItemDisplayEntity item && item.getItemStack().getItem() instanceof BlockItem blockItem && blockItem.getBlock().getDefaultState().getLuminance() > 0;
    }

    // Lit by the world where it is (sky light dims at night through the lightmap), not full bright; glowing blocks keep their glow.
    // Set again on every move (unchanged light sends nothing).
    private static Brightness light(ServerWorld world, Vec3d pos, DisplayEntity display) {
        boolean glows = glows(display);
        BlockPos at = BlockPos.ofFloored(pos);
        if (world.getBlockState(at).isOpaqueFullCube()) {
            at = at.up(); // sunk into the ground: the light over it
        }
        return new Brightness(glows ? 15 : world.getLightLevel(LightType.BLOCK, at), world.getLightLevel(LightType.SKY, at));
    }

    private static UUID spawn(ServerWorld world, DisplayEntity display, Vec3d pos, String tag, AffineTransformation transform, int teleportTicks) {
        display.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        display.addCommandTag(tag);
        display.setBrightness(light(world, pos, display));
        display.setTeleportDuration(teleportTicks);
        display.setTransformation(transform);
        world.spawnEntity(display);
        TAGS.add(tag);
        live.add(display.getUuid());
        return display.getUuid();
    }

    // Resizes / spins an item display from summonItem.
    public static void animateItem(ServerWorld world, UUID id, float size, double yaw, int duration) {
        animate(world, id, transform(cube(size), NO_OFFSET, yaw), duration);
    }

    // Smoothly changes a display's size / offset / spin over duration ticks.
    public static void animate(ServerWorld world, UUID id, float[] scale, float[] translation, double yaw, int duration) {
        animate(world, id, transform(scale, translation, yaw), duration);
    }

    public static void animate(ServerWorld world, UUID id, AffineTransformation transform, int duration) {
        if (id != null && world.getEntity(id) instanceof DisplayEntity display) {
            display.setTransformation(transform);
            display.setInterpolationDuration(duration);
            display.setStartInterpolation(0);
        }
    }

    // Always turned to face the viewer (flat items like snowballs look round from every side).
    public static void billboard(ServerWorld world, UUID id) {
        if (id != null && world.getEntity(id) instanceof DisplayEntity display) {
            display.setBillboardMode(DisplayEntity.BillboardMode.CENTER);
        }
    }

    public static void move(ServerWorld world, UUID id, Vec3d pos) {
        Entity display = id == null ? null : world.getEntity(id);
        if (display != null) {
            display.setPosition(pos.x, pos.y, pos.z);
            if (display instanceof DisplayEntity shown) {
                shown.setBrightness(light(world, pos, shown));
            }
        }
    }

    public static void discard(ServerWorld world, UUID id) {
        if (id == null) {
            return;
        }
        live.remove(id);
        Entity display = world.getEntity(id);
        if (display != null) {
            display.discard();
        }
    }

    // Removes fight displays nobody is using any more (e.g. left over after a restart).
    public static void sweepOrphans(ServerWorld world) {
        if (TAGS.isEmpty()) {
            return;
        }
        world.getEntitiesByType(
                TypeFilter.instanceOf(DisplayEntity.class),
                display -> !live.contains(display.getUuid()) && !Collections.disjoint(display.getCommandTags(), TAGS)
        ).forEach(Entity::discard);
    }

    // Debug mode: [displays in use, displays of ours in this world nobody uses (orphans the next sweep takes)].
    public static int[] displayCounts(ServerWorld world) {
        int[] counts = {live.size(), 0};
        world.getEntitiesByType(TypeFilter.instanceOf(DisplayEntity.class), display -> !live.contains(display.getUuid())
                && !Collections.disjoint(display.getCommandTags(), TAGS)).forEach(display -> counts[1]++);
        return counts;
    }

    // Server stopping: displays still in the world are nobody's in the next one, so its sweep takes them.
    static void clearAll() {
        live.clear();
        particles.clear();
    }

    // A display with one of the fight tags: never saved with its chunk (EntityMixin), its fight makes it again.
    public static boolean isFightDisplay(Entity entity) {
        return entity instanceof DisplayEntity && !TAGS.isEmpty() && !Collections.disjoint(entity.getCommandTags(), TAGS);
    }

    // A display unloading with its chunk is gone for good (fight displays aren't saved): no longer in use.
    static void register() {
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity instanceof DisplayEntity && entity.getRemovalReason() != null) { // not just untracked (a border chunk): that one comes back
                live.remove(entity.getUuid());
            }
        });
    }

    // Makes the sweep also catch displays with this tag before any have been spawned this session.
    public static void registerTag(String tag) {
        TAGS.add(tag);
    }

    // ---------- transformations ----------

    private static final float[] NO_OFFSET = {0.0F, 0.0F, 0.0F};

    private static float[] cube(float size) {
        return new float[] {size, size, size};
    }

    // Scale + translation, rotated by yaw (radians) around the vertical axis.
    public static AffineTransformation transform(float[] scale, float[] translation, double yaw) {
        return new AffineTransformation(
                new Vector3f(translation[0], translation[1], translation[2]),
                new Quaternionf(0.0F, (float) Math.sin(yaw / 2.0), 0.0F, (float) Math.cos(yaw / 2.0)),
                new Vector3f(scale[0], scale[1], scale[2]),
                new Quaternionf(NO_ROTATION)
        );
    }

    // Turns an upright lightning rod so its tip points along direction, centred on the display position.
    public static AffineTransformation rodTransform(Vec3d direction, float scale) {
        Vec3d dir = direction.normalize();
        double qx = dir.z, qy = 0.0, qz = -dir.x, qw = 1.0 + dir.y;
        if (qw < 1.0E-6) { // pointing straight down: flip 180 degrees
            qx = 1.0;
            qz = 0.0;
            qw = 0.0;
        } else {
            double length = Math.sqrt(qx * qx + qz * qz + qw * qw);
            qx /= length;
            qz /= length;
            qw /= length;
        }
        // Rotate the block centre so the rod can be shifted back onto the entity position.
        double h = 0.5 * scale;
        double tx = 2 * (qy * h - qz * h), ty = 2 * (qz * h - qx * h), tz = 2 * (qx * h - qy * h);
        double rx = h + qw * tx + (qy * tz - qz * ty);
        double ry = h + qw * ty + (qz * tx - qx * tz);
        double rz = h + qw * tz + (qx * ty - qy * tx);
        return new AffineTransformation(
                new Vector3f((float) -rx, (float) -ry, (float) -rz),
                new Quaternionf((float) qx, (float) qy, (float) qz, (float) qw),
                new Vector3f(scale, scale, scale),
                new Quaternionf(NO_ROTATION)
        );
    }

    // Offset that keeps a block of the given size centred on its position when spun by yaw.
    public static float[] centred(float size, double yaw) {
        float h = size / 2.0F;
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        return new float[] {(float) -(h * cos + h * sin), -h, (float) -(h * cos - h * sin)};
    }

    // ---------- particles (batched: one bundle per player per tick) ----------

    public static DustParticleEffect dust(int rgb, float size) {
        return new DustParticleEffect(0xFF000000 | rgb, size);
    }

    // Same as world.spawnParticles(...), but sent at the end of the tick in one bundle.
    public static void particle(ServerWorld world, ParticleEffect effect, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        queue(world, effect, false, x, y, z, count, dx, dy, dz, speed);
    }

    // One particle at an exact point.
    public static void particle(ServerWorld world, ParticleEffect effect, double x, double y, double z) {
        queue(world, effect, false, x, y, z, 1, 0, 0, 0, 0.0);
    }

    // Like the particle command's "force" mode (seen from up to 512 blocks).
    public static void forcedParticle(ServerWorld world, ParticleEffect effect, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        queue(world, effect, true, x, y, z, count, dx, dy, dz, speed);
    }

    // Evenly spaced points from 'from' to 'to' (both ends included).
    public static void line(ServerWorld world, ParticleEffect effect, Vec3d from, Vec3d to, double spacing) {
        Vec3d delta = to.subtract(from);
        int count = Math.max(1, (int) Math.ceil(delta.length() / spacing));
        for (int i = 0; i <= count; i++) {
            Vec3d p = from.add(delta.multiply(i / (double) count));
            particle(world, effect, p.x, p.y, p.z);
        }
    }

    private static void queue(ServerWorld world, ParticleEffect effect, boolean force, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        particles.computeIfAbsent(world, w -> new ArrayList<>()).add(new QueuedParticle(effect, force, x, y, z, (float) dx, (float) dy, (float) dz, (float) speed, count));
    }

    // Sends this world's queued particles to each player in range: one ParticleBatch (or, to a client without it, one bundle of vanilla packets).
    public static void flush(ServerWorld world) {
        List<QueuedParticle> queued = particles.remove(world); // removed so old worlds aren't kept in memory
        if (queued == null) {
            return;
        }
        Kind[] kinds = null;
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.getClientOptions().particleStatus() == ParticlesMode.MINIMAL) {
                continue; // their client shows none of these (forced ones too, unlike vanilla's rule): nothing to send
            }
            IntArrayList near = new IntArrayList();
            for (int i = 0; i < queued.size(); i++) {
                QueuedParticle p = queued.get(i);
                double range = p.force ? FORCED_PARTICLE_RANGE : PARTICLE_RANGE;
                if (player.squaredDistanceTo(p.x, p.y, p.z) < range * range) {
                    near.add(i);
                }
            }
            if (near.isEmpty()) {
                continue;
            }
            if (!ServerPlayNetworking.canSend(player, ParticleBatch.ID)) {
                List<Packet<? super ClientPlayPacketListener>> bundle = new ArrayList<>();
                for (int i : near) {
                    bundle.add(queued.get(i).packet());
                    if (bundle.size() >= MAX_BUNDLE) {
                        send(player, bundle);
                        bundle = new ArrayList<>();
                    }
                }
                send(player, bundle);
                continue;
            }
            if (kinds == null) {
                kinds = kinds(world, queued);
            }
            for (int from = 0; from < near.size(); from += MAX_BATCH) {
                player.networkHandler.sendPacket(ServerPlayNetworking.createS2CPacket(batch(near.subList(from, Math.min(near.size(), from + MAX_BATCH)), queued, kinds)));
            }
        }
    }

    private static Kind[] kinds(ServerWorld world, List<QueuedParticle> queued) {
        Map<ParticleEffect, ByteBuffer> encoded = new IdentityHashMap<>();
        Kind[] kinds = new Kind[queued.size()];
        for (int i = 0; i < kinds.length; i++) {
            QueuedParticle p = queued.get(i);
            kinds[i] = new Kind(encoded.computeIfAbsent(p.effect, effect -> {
                RegistryByteBuf buf = new RegistryByteBuf(Unpooled.buffer(), world.getRegistryManager());
                ParticleTypes.PACKET_CODEC.encode(buf, effect);
                byte[] bytes = new byte[buf.readableBytes()];
                buf.readBytes(bytes);
                buf.release();
                return ByteBuffer.wrap(bytes);
            }), p.force);
        }
        return kinds;
    }

    private static ParticleBatch batch(List<Integer> near, List<QueuedParticle> queued, Kind[] kinds) {
        Map<Kind, List<QueuedParticle>> groups = new LinkedHashMap<>();
        for (int i : near) {
            groups.computeIfAbsent(kinds[i], kind -> new ArrayList<>()).add(queued.get(i));
        }
        List<ParticleBatch.Group> out = new ArrayList<>(groups.size());
        for (List<QueuedParticle> group : groups.values()) {
            QueuedParticle anchor = group.getFirst();
            float[] e = new float[group.size() * ParticleBatch.STRIDE];
            int i = 0;
            for (QueuedParticle p : group) {
                e[i++] = (float) (p.x - anchor.x);
                e[i++] = (float) (p.y - anchor.y);
                e[i++] = (float) (p.z - anchor.z);
                e[i++] = p.dx;
                e[i++] = p.dy;
                e[i++] = p.dz;
                e[i++] = p.speed;
                e[i++] = p.count;
            }
            out.add(new ParticleBatch.Group(anchor.effect, anchor.force, anchor.x, anchor.y, anchor.z, e));
        }
        return new ParticleBatch(out);
    }

    private static void send(ServerPlayerEntity player, List<Packet<? super ClientPlayPacketListener>> packets) {
        if (packets.size() == 1) {
            player.networkHandler.sendPacket(packets.get(0));
        } else if (!packets.isEmpty()) {
            player.networkHandler.sendPacket(new BundleS2CPacket(packets));
        }
    }

    // ---------- sounds / commands / misc ----------

    // Same as "playsound <id> hostile @a <pos> <volume> <pitch>", without parsing a command.
    public static void playSound(ServerWorld world, Vec3d pos, String id, float volume, float pitch) {
        RegistryEntry<SoundEvent> sound = sounds.computeIfAbsent(id, key -> {
            Identifier identifier = Identifier.of(key);
            return Registries.SOUND_EVENT.getEntry(identifier)
                    .<RegistryEntry<SoundEvent>>map(entry -> entry)
                    .orElseGet(() -> RegistryEntry.of(SoundEvent.of(identifier)));
        });
        world.playSound(null, pos.x, pos.y, pos.z, sound, SoundCategory.HOSTILE, volume, pitch);
    }

    public static void run(ServerWorld world, Vec3d pos, String command) {
        world.getServer().getCommandManager().executeWithPrefix(
                world.getServer().getCommandSource().withWorld(world).withPosition(pos).withSilent(),
                command
        );
    }

    // Survival/adventure player who can be hit by the fight's attacks.
    public static boolean isFighter(ServerPlayerEntity player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    public static int lerpColor(int from, int to, double t) {
        int r = (int) Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = (int) Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = (int) Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (r << 16) | (g << 8) | b;
    }

    public static double easeOut(double t) {
        return 1.0 - (1.0 - t) * (1.0 - t);
    }

    public static double smooth(double t) {
        return t * t * (3.0 - 2.0 * t);
    }
}
