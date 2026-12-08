package fourfootnothing.structuresexpanded.boss.pupil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.effect.Frozen;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// Phases 2-3 of the Illusioner's Pupil. Ice beams: a thin line marks where it will shoot (1.5s), then an icicle shoots out along it.
// Banner laser: its banner flies up above it, turns to follow a player while one blue line from the banner's centre marks the
// path (2s), stops following 0.75s before it fires (a chance to get out of the way), then fires a giant icicle along it.
// Icicles grow out from the caster, thinner the further they reach: blue ice, then packed ice, then ice at the tip.
// Both are locked once aimed, so they can be dodged; they stop at the first block (ice spikes give cover). The Pupil's freeze
// whoever they hit for 1s; clones fire weak ones that don't. Saved with the world (icicle and flying banner made again).
public final class PupilIceBeams {

    private static final int BEAM_WARN = 30, BANNER_WARN = 40, BANNER_RISE = 20, FIRE_TICKS = 14, SHRINK = 4, BANNER_RETURN = 15;
    private static final int LOCK_TICKS = 15; // the banner stops following its target this long before it fires
    private static final double LENGTH = 36, BEAM_WIDTH = 0.9, BANNER_WIDTH = 2.6, BANNER_HEIGHT = 4;
    private static final double SEGMENT = 1.2, TIP = 0.2; // icicle piece length; the tip is this share of the base width
    private static final int SEGMENTS_PER_TICK = 4;       // how fast it shoots out
    private static final float BANNER_DAMAGE = 16;
    private static final int FREEZE_TICKS = 20;
    private static final DustParticleEffect BEAM_MARK = CoppercaDisplays.dust(0x9FD8FF, 1.0F);
    private static final DustParticleEffect BANNER_MARK = CoppercaDisplays.dust(0x3C78FF, 1.4F);
    private static final BlockState BASE = Blocks.BLUE_ICE.getDefaultState(), MIDDLE = Blocks.PACKED_ICE.getDefaultState(), END = Blocks.ICE.getDefaultState();

    private static final class Beam {
        static final Codec<Beam> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("caster").forGetter(b -> b.caster),
                Codec.FLOAT.fieldOf("damage").forGetter(b -> b.damage),
                Codec.INT.fieldOf("freeze").forGetter(b -> b.freeze),
                Codec.BOOL.fieldOf("banner").forGetter(b -> b.banner),
                Uuids.INT_STREAM_CODEC.listOf().xmap(list -> (Set<UUID>) new HashSet<>(list), List::copyOf).fieldOf("hit").forGetter(b -> b.hit),
                Vec3d.CODEC.optionalFieldOf("from").forGetter(b -> Optional.ofNullable(b.from)),
                Vec3d.CODEC.optionalFieldOf("dir").forGetter(b -> Optional.ofNullable(b.dir)),
                Codec.DOUBLE.fieldOf("length").forGetter(b -> b.length),
                Codec.INT.fieldOf("age").forGetter(b -> b.age),
                Uuids.INT_STREAM_CODEC.optionalFieldOf("target").forGetter(b -> Optional.ofNullable(b.target)),
                ItemStack.OPTIONAL_CODEC.fieldOf("banner_stack").forGetter(b -> b.bannerStack)
        ).apply(instance, (caster, damage, freeze, banner, hit, from, dir, length, age, target, stack) -> {
            Beam b = new Beam(null, caster, damage, freeze, banner);
            b.hit.addAll(hit);
            b.from = from.orElse(null);
            b.dir = dir.orElse(null);
            b.length = length;
            b.age = age;
            b.target = target.orElse(null);
            b.bannerStack = stack;
            b.loaded = true;
            return b;
        }));

        ServerWorld world; // null: read from a save, set on its first tick
        boolean loaded; // read from a save: its icicle and banner are made again
        final UUID caster;
        final float damage;
        final int freeze;
        final boolean banner;
        final Set<UUID> hit = new HashSet<>();
        final List<UUID> segments = new ArrayList<>();
        Vec3d from, dir;
        double length;
        int age;
        UUID target; // the banner's, followed until it locks
        UUID bannerDisplay;
        ItemStack bannerStack = ItemStack.EMPTY;

        Beam(ServerWorld world, UUID caster, float damage, int freeze, boolean banner) {
            this.world = world;
            this.caster = caster;
            this.damage = damage;
            this.freeze = freeze;
            this.banner = banner;
        }

        int aimAt() {
            return banner ? BANNER_RISE : 0;
        }

        int fireAt() {
            return aimAt() + (banner ? BANNER_WARN : BEAM_WARN);
        }

        double width() {
            return banner ? BANNER_WIDTH : BEAM_WIDTH;
        }

        // Icicle width at a share (0 base - 1 tip) of its length.
        double width(double t) {
            return width() * (1 - (1 - TIP) * t);
        }
    }

    private static final SavedList<Beam> BEAMS = new SavedList<>("pupil_beams", Beam.CODEC);

    static void register() { // loads the saved list's type at startup
    }

    // A thin icicle from the caster's eyes at the player (the Pupil freezes, clones don't).
    public static void beam(ServerWorld world, MobEntity caster, ServerPlayerEntity target, float damage, boolean freezes) {
        Beam beam = new Beam(world, caster.getUuid(), damage, freezes ? FREEZE_TICKS : 0, false);
        aim(beam, caster.getEyePos(), target);
        BEAMS.of(world).add(beam);
        CoppercaDisplays.playSound(world, caster.getPos(), "minecraft:entity.evoker.prepare_attack", 1.5F, 1.4F);
    }

    // The banner leaves its head, rises above it, then aims at whoever is nearest.
    static void banner(ServerWorld world, MobEntity pupil) {
        ItemStack stack = pupil.getEquippedStack(EquipmentSlot.HEAD);
        if (stack.isEmpty() || bannerOut(world, pupil.getUuid())) {
            return;
        }
        Beam beam = new Beam(world, pupil.getUuid(), BANNER_DAMAGE, FREEZE_TICKS, true);
        beam.bannerStack = stack.copy();
        pupil.equipStack(EquipmentSlot.HEAD, ItemStack.EMPTY);
        beam.bannerDisplay = bannerDisplay(world, beam, bannerSpot(pupil, 0));
        BEAMS.of(world).add(beam);
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:item.armor.equip_elytra", 2F, 0.6F);
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:entity.illusioner.prepare_mirror", 2F, 0.8F);
    }

    // Its banner is up in the air right now (not on its head).
    static boolean bannerOut(ServerWorld world, UUID caster) {
        return BEAMS.of(world).stream().anyMatch(beam -> beam.banner && beam.caster.equals(caster));
    }

    private static UUID bannerDisplay(ServerWorld world, Beam beam, Vec3d at) {
        return CoppercaDisplays.summonItem(world, at, beam.bannerStack, PupilBoss.FX_TAG,
                CoppercaDisplays.transform(new float[] {2, 2, 2}, new float[] {0, 0, 0}, Math.PI), 2); // turned so the pattern, not the frame, faces its target
    }

    // Read from a save: the banner where it was, the icicle grown as far as it had.
    private static void restore(ServerWorld world, Beam beam, MobEntity caster) {
        beam.loaded = false;
        if (beam.banner) {
            beam.bannerDisplay = bannerDisplay(world, beam, beam.age < beam.aimAt() || beam.from == null
                    ? bannerSpot(caster, CoppercaDisplays.easeOut(beam.age / (double) BANNER_RISE)) : beam.from);
            if (beam.dir != null) {
                face(world, beam);
            }
        }
        int growing = beam.age - beam.fireAt();
        if (growing > 0 && growing < FIRE_TICKS) {
            for (int i = 0; i < growing; i++) {
                grow(world, beam);
            }
        }
    }

    static void tick(ServerWorld world) {
        Iterator<Beam> it = BEAMS.of(world).iterator();
        while (it.hasNext()) {
            Beam beam = it.next();
            beam.world = world;
            if (SavedList.waits(world, beam.caster)) {
                continue;
            }
            Entity caster = world.getEntity(beam.caster);
            if (beam.loaded && caster instanceof MobEntity mob) {
                restore(world, beam, mob);
            }
            if (!(caster instanceof MobEntity mob) || !caster.isAlive() || !step(world, beam, mob)) {
                end(world, beam, caster instanceof MobEntity mob && caster.isAlive() ? mob : null);
                it.remove();
            }
        }
    }

    // One tick of a beam; false once it's done.
    private static boolean step(ServerWorld world, Beam beam, MobEntity caster) {
        int age = beam.age++;
        if (beam.banner && age < beam.aimAt()) {
            CoppercaDisplays.move(world, beam.bannerDisplay, bannerSpot(caster, CoppercaDisplays.easeOut(age / (double) BANNER_RISE)));
            return true;
        }
        int fireAt = beam.fireAt();
        if (beam.banner && age == beam.aimAt()) {
            ServerPlayerEntity target = StructureBosses.nearestFighter(world, caster.getPos(), StructureBosses.FIGHT_RANGE);
            if (target == null) {
                return false;
            }
            beam.target = target.getUuid();
            aim(beam, bannerSpot(caster, 1), target);
            face(world, beam);
            CoppercaDisplays.playSound(world, beam.from, "minecraft:item.crossbow.loading_start", 2F, 0.6F);
        } else if (beam.banner && age < fireAt - LOCK_TICKS) { // the banner turns after its target...
            if (world.getEntity(beam.target) instanceof ServerPlayerEntity target && CoppercaDisplays.isFighter(target)) {
                aim(beam, beam.from, target);
                face(world, beam);
            }
        } else if (beam.banner && age == fireAt - LOCK_TICKS) { // ...then holds still: this is where it will shoot
            CoppercaDisplays.playSound(world, beam.from, "minecraft:block.beacon.power_select", 2F, 1.6F);
        }
        if (age < fireAt) {
            if (age % 3 == 0) {
                mark(world, beam);
            }
            return true;
        }
        if (age == fireAt) {
            fireSounds(world, beam);
        }
        if (age < fireAt + FIRE_TICKS) {
            grow(world, beam);
            hitPlayers(world, beam, caster);
            if (age == fireAt + FIRE_TICKS - SHRINK) {
                shrink(world, beam);
            }
            return true;
        }
        beam.segments.forEach(id -> CoppercaDisplays.discard(world, id));
        beam.segments.clear();
        if (beam.banner && age < fireAt + FIRE_TICKS + BANNER_RETURN) { // the banner flies back onto its head
            double t = (age - fireAt - FIRE_TICKS) / (double) BANNER_RETURN;
            CoppercaDisplays.move(world, beam.bannerDisplay, beam.from.lerp(bannerSpot(caster, 0), CoppercaDisplays.smooth(t)));
            return true;
        }
        return false;
    }

    // The flying banner turns to face along the beam.
    private static void face(ServerWorld world, Beam beam) {
        Entity banner = world.getEntity(beam.bannerDisplay);
        if (banner != null) {
            banner.setYaw((float) (MathHelper.atan2(-beam.dir.x, beam.dir.z) * MathHelper.DEGREES_PER_RADIAN));
            banner.setPitch((float) (-Math.asin(MathHelper.clamp(beam.dir.y, -1, 1)) * MathHelper.DEGREES_PER_RADIAN));
        }
    }

    private static void aim(Beam beam, Vec3d from, ServerPlayerEntity target) {
        beam.from = from;
        beam.dir = target.getBoundingBox().getCenter().subtract(from).normalize();
        Vec3d to = from.add(beam.dir.multiply(LENGTH));
        HitResult hit = beam.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, target));
        beam.length = hit.getType() == HitResult.Type.BLOCK ? from.distanceTo(hit.getPos()) : LENGTH;
    }

    // Where it will shoot: one thin line from the caster's eyes / the banner's centre.
    private static void mark(ServerWorld world, Beam beam) {
        Vec3d to = beam.from.add(beam.dir.multiply(beam.length));
        CoppercaDisplays.line(world, beam.banner ? BANNER_MARK : BEAM_MARK, beam.from, to, beam.banner ? 0.6 : 0.7);
    }

    // The next pieces of the icicle shoot out (each a bit thinner, the ice paler towards the tip).
    private static void grow(ServerWorld world, Beam beam) {
        int total = (int) Math.ceil(beam.length / SEGMENT);
        for (int n = 0; n < SEGMENTS_PER_TICK && beam.segments.size() < total; n++) {
            int i = beam.segments.size();
            double start = i * SEGMENT, piece = Math.min(SEGMENT, beam.length - start), t = (start + piece / 2) / beam.length;
            BlockState ice = t < 1 / 3.0 ? BASE : t < 2 / 3.0 ? MIDDLE : END;
            Vec3d at = beam.from.add(beam.dir.multiply(start));
            beam.segments.add(CoppercaDisplays.summonBlock(world, at, ice, PupilBoss.FX_TAG, transform(beam.dir, beam.width(t), piece * 1.02), 1));
            if (i % 2 == 0) {
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0.03);
            }
        }
    }

    private static void shrink(ServerWorld world, Beam beam) {
        for (int i = 0; i < beam.segments.size(); i++) {
            double start = i * SEGMENT;
            CoppercaDisplays.animate(world, beam.segments.get(i), transform(beam.dir, 0, Math.min(SEGMENT, beam.length - start)), SHRINK);
        }
    }

    private static void fireSounds(ServerWorld world, Beam beam) {
        Vec3d to = beam.from.add(beam.dir.multiply(beam.length));
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, to.x, to.y, to.z, beam.banner ? 40 : 12, 0.6, 0.6, 0.6, 0.15);
        if (beam.banner) {
            CoppercaDisplays.playSound(world, beam.from, "minecraft:entity.warden.sonic_boom", 2.5F, 1.4F);
            CoppercaDisplays.playSound(world, to, "minecraft:block.glass.break", 2F, 0.5F);
        } else {
            CoppercaDisplays.playSound(world, beam.from, "minecraft:entity.player.hurt_freeze", 1.5F, 1.4F);
            CoppercaDisplays.playSound(world, beam.from, "minecraft:block.amethyst_block.break", 1.5F, 0.6F);
        }
    }

    // Anyone the grown part of the icicle passes through (once per beam).
    private static void hitPlayers(ServerWorld world, Beam beam, LivingEntity caster) {
        double reach = Math.min(beam.length, beam.segments.size() * SEGMENT);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, beam.from, reach + 2)) {
            if (beam.hit.contains(player.getUuid())) {
                continue;
            }
            boolean inside = false;
            for (double y = player.getY() + 0.2; y <= player.getY() + player.getHeight() - 0.2 + 1e-3 && !inside; y += 0.6) {
                Vec3d point = new Vec3d(player.getX(), y, player.getZ());
                double along = Math.clamp(point.subtract(beam.from).dotProduct(beam.dir), 0, reach);
                inside = point.distanceTo(beam.from.add(beam.dir.multiply(along))) <= beam.width(along / beam.length) / 2 + 0.4;
            }
            if (inside) {
                beam.hit.add(player.getUuid());
                player.damage(world, world.getDamageSources().mobAttack(caster), beam.damage);
                if (beam.freeze > 0) {
                    Frozen.freeze(player, beam.freeze);
                }
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, player.getX(), player.getBodyY(0.5), player.getZ(), 15, 0.3, 0.5, 0.3, 0.05);
            }
        }
    }

    // Beam or clone gone: its icicle goes; a banner goes back on its head (if it's still alive).
    private static void end(ServerWorld world, Beam beam, MobEntity caster) {
        beam.segments.forEach(id -> CoppercaDisplays.discard(world, id));
        beam.segments.clear();
        CoppercaDisplays.discard(world, beam.bannerDisplay);
        if (beam.banner && caster != null && caster.getEquippedStack(EquipmentSlot.HEAD).isEmpty()) {
            caster.equipStack(EquipmentSlot.HEAD, beam.bannerStack);
        }
    }

    // A fight is over: its beams stop now (banner back on its head).
    public static void clear(ServerWorld world, UUID caster) {
        BEAMS.of(world).removeIf(beam -> {
            if (beam.caster.equals(caster)) {
                end(world, beam, world.getEntity(caster) instanceof MobEntity mob && mob.isAlive() ? mob : null);
                return true;
            }
            return false;
        });
    }

    private static Vec3d bannerSpot(MobEntity caster, double rise) {
        return caster.getPos().add(0, caster.getHeight() + 0.4 + rise * BANNER_HEIGHT, 0);
    }

    // A block stretched from its position along dir: width x width across, length long, centred on the line.
    private static AffineTransformation transform(Vec3d dir, double width, double length) {
        Quaternionf rotation = new Quaternionf().rotationTo(new Vector3f(0, 0, 1), new Vector3f((float) dir.x, (float) dir.y, (float) dir.z));
        Vector3f offset = rotation.transform(new Vector3f((float) -width / 2, (float) -width / 2, 0));
        return new AffineTransformation(offset, rotation, new Vector3f((float) width, (float) width, (float) length), new Quaternionf());
    }
}
