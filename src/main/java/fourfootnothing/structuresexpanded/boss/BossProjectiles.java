package fourfootnothing.structuresexpanded.boss;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// Thrown display "projectiles" for the structure bosses (Golem's dirt and roses, Alexnoseder's axe).
// Flies with gravity, optionally tumbles, hits survival players (callback) or breaks on blocks.
// Saved ones (a Kind: what a hit / landing does, by name, with its owner and some data) live in a persistent attachment on their world, so
// they fly on after a restart (a new display where the old one was); they wait while their owner's fight is paused (BossSaves), their
// owner isn't loaded (yet: entities load after their chunks) or their chunk isn't loaded; an owner killed or discarded lets them go on
// without it. Launched with plain callbacks they aren't saved (bosses whose fights aren't saved yet).
public class BossProjectiles {

    public static final String TAG = "structure_boss_projectile";
    private static final int MAX_AGE = 100;
    private static final double HIT_MARGIN = 0.3;

    // What happens when it hits a player / lands (impact = where it stopped).
    public interface OnHit {
        void hit(ServerWorld world, ServerPlayerEntity player, Vec3d impact);
    }

    public interface OnBreak {
        void breakAt(ServerWorld world, Vec3d impact);
    }

    // A saved projectile's effects: owner is its boss (null once gone), data what it was launched with.
    public interface KindHit {
        void hit(ServerWorld world, @Nullable Entity owner, ServerPlayerEntity player, Vec3d impact, NbtCompound data);
    }

    public interface KindLand {
        void land(ServerWorld world, @Nullable Entity owner, Vec3d impact, NbtCompound data);
    }

    public record Kind(String id, KindHit hit, KindLand land) {
    }

    private static final Map<String, Kind> KINDS = new HashMap<>();

    // Registered once per kind (a static field of the attack's class), before any is launched or loaded.
    public static Kind kind(String id, KindHit hit, KindLand land) {
        Kind kind = new Kind(id, hit, land);
        KINDS.put(id, kind);
        return kind;
    }

    private static final class Projectile {
        static final Codec<Projectile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("kind").forGetter(p -> p.kind),
                Uuids.INT_STREAM_CODEC.optionalFieldOf("owner").forGetter(p -> Optional.ofNullable(p.owner)),
                NbtCompound.CODEC.fieldOf("data").forGetter(p -> p.data),
                Uuids.INT_STREAM_CODEC.fieldOf("display").forGetter(p -> p.display),
                BlockState.CODEC.optionalFieldOf("state").forGetter(p -> Optional.ofNullable(p.state)),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("stack").forGetter(p -> Optional.ofNullable(p.stack)),
                Codec.FLOAT.fieldOf("size").forGetter(p -> p.size),
                Codec.FLOAT.fieldOf("spin").forGetter(p -> p.spin),
                Codec.BOOL.fieldOf("axe").forGetter(p -> p.axe),
                Codec.DOUBLE.fieldOf("gravity").forGetter(p -> p.gravity),
                Vec3d.CODEC.fieldOf("pos").forGetter(p -> p.pos),
                Vec3d.CODEC.fieldOf("velocity").forGetter(p -> p.velocity),
                Codec.FLOAT.fieldOf("angle").forGetter(p -> p.angle),
                Codec.INT.fieldOf("age").forGetter(p -> p.age)
        ).apply(instance, (kind, owner, data, display, state, stack, size, spin, axe, gravity, pos, velocity, angle, age) -> {
            Projectile p = new Projectile(null, display, state.isPresent(), size, spin, gravity, null, null, pos, velocity);
            p.kind = kind;
            p.owner = owner.orElse(null);
            p.data = data;
            p.state = state.orElse(null);
            p.stack = stack.orElse(null);
            p.axe = axe;
            p.angle = angle;
            p.age = age;
            p.loaded = true;
            return p;
        }));

        final ServerWorld world; // unsaved ones only (saved ones belong to the world holding them)
        UUID display;
        final boolean block;
        final float size;
        final float spin; // radians per tick (0 = no tumbling)
        boolean axe;      // flies edge first (axeTransform)
        final double gravity;
        final OnHit onHit;
        final OnBreak onBreak;
        String kind; // saved ones: their Kind, owner, data and look (to make the display again)
        UUID owner;
        NbtCompound data;
        BlockState state;
        ItemStack stack;
        boolean loaded;
        Vec3d pos;
        Vec3d velocity;
        float angle;
        int age;

        Projectile(ServerWorld world, UUID display, boolean block, float size, float spin, double gravity, OnHit onHit, OnBreak onBreak, Vec3d pos, Vec3d velocity) {
            this.world = world;
            this.display = display;
            this.block = block;
            this.size = size;
            this.spin = spin;
            this.gravity = gravity;
            this.onHit = onHit;
            this.onBreak = onBreak;
            this.pos = pos;
            this.velocity = velocity;
        }
    }

    private static final AttachmentType<List<Projectile>> SAVED = AttachmentRegistry.createPersistent(Structuresexpanded.id("boss_projectiles"),
            Projectile.CODEC.listOf().xmap(ArrayList::new, list -> list));
    private static final List<Projectile> PROJECTILES = new ArrayList<>();
    private static final List<Projectile> LAUNCHED = new ArrayList<>(); // launched from a hit/break callback mid-tick (the Pupil's bursting ice balls)
    private static final List<Projectile> LAUNCHED_SAVED = new ArrayList<>(); // the same for saved throws (into the ticking world's list after)
    private static boolean ticking;

    public static void register() {
        CoppercaDisplays.registerTag(TAG); // leftovers after a restart are swept
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            List<Projectile> saved = world.getAttached(SAVED);
            if (saved != null && entity.getRemovalReason() != null && entity.getRemovalReason().shouldDestroy()) {
                saved.stream().filter(p -> entity.getUuid().equals(p.owner)).forEach(p -> p.owner = null); // gone for good: they stop waiting for it
            }
        });
    }

    // A centred block display (e.g. a held block before it's thrown).
    public static UUID summonBlock(ServerWorld world, Vec3d centre, BlockState state, float size) {
        return CoppercaDisplays.summonBlock(world, centre, state, TAG, spinTransform(size, 0, true), 1);
    }

    public static UUID summonItem(ServerWorld world, Vec3d centre, ItemStack stack, float size) {
        return CoppercaDisplays.summonItem(world, centre, stack, TAG, spinTransform(size, 0, false), 1);
    }

    // An item display held like a thrown axe: its flat side to the left and right, its edge towards the target.
    public static UUID summonAxe(ServerWorld world, Vec3d centre, ItemStack stack, float size) {
        return CoppercaDisplays.summonItem(world, centre, stack, TAG, axeTransform(size, 0), 1);
    }

    // Launches a display from summonAxe: it spins forwards in the plane of its flight, blade leading.
    public static void launchAxe(ServerWorld world, UUID display, float size, float spin, Vec3d pos, Vec3d velocity, double gravity, OnHit onHit, OnBreak onBreak) {
        launch(world, display, false, size, spin, pos, velocity, gravity, onHit, onBreak, true);
    }

    // Launches a display from summonBlock/summonItem.
    public static void launch(ServerWorld world, UUID display, boolean block, float size, float spin, Vec3d pos, Vec3d velocity, double gravity, OnHit onHit, OnBreak onBreak) {
        launch(world, display, block, size, spin, pos, velocity, gravity, onHit, onBreak, false);
    }

    private static void launch(ServerWorld world, UUID display, boolean block, float size, float spin, Vec3d pos, Vec3d velocity, double gravity, OnHit onHit, OnBreak onBreak, boolean axe) {
        face(world, display, velocity);
        Projectile projectile = new Projectile(world, display, block, size, spin, gravity, onHit, onBreak, pos, velocity);
        projectile.axe = axe;
        (ticking ? LAUNCHED : PROJECTILES).add(projectile);
    }

    // A saved launch: its look is read off the display (made again from it after a restart).
    public static void launch(ServerWorld world, Kind kind, @Nullable Entity owner, NbtCompound data, UUID display, float size, float spin, Vec3d pos, Vec3d velocity,
                              double gravity, boolean axe) {
        Entity entity = world.getEntity(display);
        if (!(entity instanceof DisplayEntity)) {
            return; // nothing to show: it would fly on invisible after a reload
        }
        BlockState state = entity instanceof DisplayEntity.BlockDisplayEntity shown ? shown.getBlockState() : null;
        Projectile p = new Projectile(null, display, state != null, size, spin, gravity, null, null, pos, velocity);
        p.kind = kind.id();
        p.owner = owner == null ? null : owner.getUuid();
        p.data = data;
        p.state = state;
        p.stack = entity instanceof DisplayEntity.ItemDisplayEntity shown ? shown.getItemStack().copy() : state == null ? ItemStack.EMPTY : null;
        p.axe = axe;
        face(world, display, velocity);
        if (ticking) {
            LAUNCHED_SAVED.add(p);
        } else {
            world.getAttachedOrCreate(SAVED, ArrayList::new).add(p);
        }
    }

    private static void face(ServerWorld world, UUID display, Vec3d velocity) {
        if (world.getEntity(display) instanceof DisplayEntity entity) {
            entity.setYaw((float) (MathHelper.atan2(-velocity.x, velocity.z) * MathHelper.DEGREES_PER_RADIAN)); // tumble along the flight path
        }
    }

    // Velocity that reaches 'to' in 'ticks' ticks with this gravity (velocity is updated before each move).
    public static Vec3d aim(Vec3d from, Vec3d to, int ticks, double gravity) {
        Vec3d delta = to.subtract(from);
        return new Vec3d(delta.x / ticks, delta.y / ticks + gravity * (ticks + 1) / 2.0, delta.z / ticks);
    }

    // Flight time for a throw of about this speed (blocks per tick), clamped.
    public static int flightTicks(Vec3d from, Vec3d to, double speed, int min, int max) {
        return MathHelper.clamp((int) Math.round(from.distanceTo(to) / speed), min, max);
    }

    public static void tick(ServerWorld world) {
        ticking = true;
        try {
            tickProjectiles(world);
        } finally {
            ticking = false;
            PROJECTILES.addAll(LAUNCHED); // they fly from next tick
            LAUNCHED.clear();
            if (!LAUNCHED_SAVED.isEmpty()) {
                world.getAttachedOrCreate(SAVED, ArrayList::new).addAll(LAUNCHED_SAVED);
                LAUNCHED_SAVED.clear();
            }
        }
    }

    private static void tickProjectiles(ServerWorld world) {
        tickList(world, PROJECTILES.iterator(), false);
        List<Projectile> saved = world.getAttached(SAVED);
        if (saved != null) {
            tickList(world, saved.iterator(), true);
        }
    }

    private static void tickList(ServerWorld world, Iterator<Projectile> it, boolean saved) {
        while (it.hasNext()) {
            Projectile p = it.next();
            if (!saved && p.world != world) {
                continue;
            }
            if (saved && (BossSaves.isPaused(p.owner) || p.owner != null && world.getEntity(p.owner) == null
                    || !world.getChunkManager().isChunkLoaded(MathHelper.floor(p.pos.x) >> 4, MathHelper.floor(p.pos.z) >> 4))) {
                continue; // waits with its fight (paused, or its boss not loaded)
            }
            if (saved && (p.loaded || world.getEntity(p.display) == null)) {
                reload(world, p); // read from a save, or its chunk was unloaded (fight displays aren't saved)
            }
            Entity display = world.getEntity(p.display);
            if (display == null || ++p.age > MAX_AGE) {
                CoppercaDisplays.discard(world, p.display);
                it.remove();
                continue;
            }
            p.velocity = p.velocity.add(0, -p.gravity, 0);
            Vec3d next = p.pos.add(p.velocity);
            Vec3d from = p.pos;
            ServerPlayerEntity hitPlayer = world.getEntitiesByClass(ServerPlayerEntity.class, new Box(from, next).expand(1),
                            player -> CoppercaDisplays.isFighter(player) && hits(player.getBoundingBox().expand(HIT_MARGIN), from, next))
                    .stream().findFirst().orElse(null);
            Vec3d impact = null;
            if (hitPlayer != null) {
                impact = hitPlayer.getBoundingBox().getCenter();
                if (saved) {
                    Kind kind = KINDS.get(p.kind);
                    if (kind != null) {
                        kind.hit().hit(world, owner(world, p), hitPlayer, impact, p.data);
                    }
                } else {
                    p.onHit.hit(world, hitPlayer, impact);
                }
            } else if (p.age > 2) { // don't break on the thrower's own feet
                HitResult blockHit = world.raycast(new RaycastContext(from, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, display));
                if (blockHit.getType() == HitResult.Type.BLOCK) {
                    impact = blockHit.getPos();
                }
            }
            if (impact != null) {
                if (saved) {
                    Kind kind = KINDS.get(p.kind);
                    if (kind != null) {
                        kind.land().land(world, owner(world, p), impact, p.data);
                    }
                } else {
                    p.onBreak.breakAt(world, impact);
                }
                CoppercaDisplays.discard(world, p.display);
                it.remove();
                continue;
            }
            p.pos = next;
            display.setPosition(next.x, next.y, next.z);
            if (p.spin != 0 && p.age % 2 == 0) {
                p.angle += p.spin * 2;
                CoppercaDisplays.animate(world, p.display, p.axe ? axeTransform(p.size, p.angle) : spinTransform(p.size, p.angle, p.block), 2);
            }
        }
    }

    @Nullable
    private static Entity owner(ServerWorld world, Projectile p) {
        return p.owner == null ? null : world.getEntity(p.owner);
    }

    // Read from a save: the old display (if loaded) goes, a new one stands where it was.
    private static void reload(ServerWorld world, Projectile p) {
        p.loaded = false;
        CoppercaDisplays.discard(world, p.display);
        p.display = p.state != null ? CoppercaDisplays.summonBlock(world, p.pos, p.state, TAG, spinTransform(p.size, p.angle, true), 1)
                : CoppercaDisplays.summonItem(world, p.pos, p.stack, TAG, p.axe ? axeTransform(p.size, p.angle) : spinTransform(p.size, p.angle, false), 1);
        face(world, p.display, p.velocity);
    }

    private static boolean hits(Box box, Vec3d from, Vec3d to) {
        return box.contains(from) || box.raycast(from, to).isPresent();
    }

    // Scale + end-over-end rotation around the display's centre (block models start at a corner, item models are centred).
    public static AffineTransformation spinTransform(float size, float angle, boolean block) {
        Quaternionf rotation = new Quaternionf().rotateX(angle);
        Vector3f offset = block ? rotation.transform(new Vector3f(size / 2)).negate() : new Vector3f();
        return new AffineTransformation(offset, rotation, new Vector3f(size), new Quaternionf());
    }

    // An axe item turned edge-on to its flight (item displays are drawn turned half round: -90 degrees puts the blade in front), spun end over end.
    public static AffineTransformation axeTransform(float size, float angle) {
        return new AffineTransformation(new Vector3f(), new Quaternionf().rotateX(angle).rotateY(-MathHelper.HALF_PI), new Vector3f(size), new Quaternionf());
    }

    // Server stopping: nothing kept for the next world (entries hold the old world, which would stay in memory).
    public static void clearAll() {
        PROJECTILES.clear();
        LAUNCHED.clear();
        LAUNCHED_SAVED.clear();
    }
}
