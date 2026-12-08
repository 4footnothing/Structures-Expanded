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
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// Phases 2-3 of the Illusioner's Pupil, every 12s: it sends a curved wave of water rolling across the circle at a player; the strip of
// floor it will cross lights up for two seconds first.
// Anyone it catches takes a little damage and is frozen for 3s (Freeze). It's knee high, so it can be jumped. Saved with the world.
final class PupilWaterWave {

    private static final int HALF_WIDTH = 3, WARN = 40;  // 7 blocks wide
    private static final double MARK_STEP = 1.5;         // between the lit rows of its path
    private static final DustParticleEffect PATH = CoppercaDisplays.dust(0x1437E6, 1.4F); // deep blue: stands out on the pale ice
    private static final double SPEED = 0.6, CURVE = 0.05, THICKNESS = 0.8;
    private static final float HEIGHT = 1.2F, DAMAGE = 2;
    private static final int FREEZE_TICKS = 60;
    private static final BlockState WATER = Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState();

    private static final class Wave {
        static final Codec<Wave> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("pupil").forGetter(w -> w.pupil),
                Vec3d.CODEC.fieldOf("origin").forGetter(w -> w.origin),
                Vec3d.CODEC.fieldOf("dir").forGetter(w -> w.dir),
                Uuids.INT_STREAM_CODEC.listOf().xmap(list -> (Set<UUID>) new HashSet<>(list), List::copyOf).fieldOf("hit").forGetter(w -> w.hit),
                Codec.DOUBLE.fieldOf("travelled").forGetter(w -> w.travelled),
                Codec.INT.fieldOf("age").forGetter(w -> w.age)
        ).apply(instance, (pupil, origin, dir, hit, travelled, age) -> {
            Wave w = new Wave(pupil, origin, dir);
            w.hit.addAll(hit);
            w.travelled = travelled;
            w.age = age;
            w.loaded = age >= WARN;
            return w;
        }));

        final UUID pupil;
        PupilArena arena; // its fight's (PupilArena.ofOwner)
        final Vec3d origin, dir, side;
        final List<UUID> parts = new ArrayList<>();
        final Set<UUID> hit = new HashSet<>();
        double travelled;
        int age;
        boolean loaded; // read from a save with the water out: made again

        Wave(UUID pupil, Vec3d origin, Vec3d dir) {
            this.pupil = pupil;
            this.origin = origin;
            this.dir = dir;
            this.side = new Vec3d(-dir.z, 0, dir.x);
        }

        // Where the wave's piece at this sideways offset is (the middle runs ahead, so it curves).
        Vec3d at(int offset) {
            return origin.add(dir.multiply(travelled - CURVE * offset * offset)).add(side.multiply(offset));
        }
    }

    private static final SavedList<Wave> WAVES = new SavedList<>("pupil_waves", Wave.CODEC);

    static void register() { // loads the saved list's type at startup
    }

    static void start(ServerWorld world, MobEntity pupil, ServerPlayerEntity target, PupilArena arena) {
        Vec3d origin = arena.surface(pupil.getX(), pupil.getZ());
        Vec3d toward = new Vec3d(target.getX() - origin.x, 0, target.getZ() - origin.z);
        Wave wave = new Wave(pupil.getUuid(), origin, toward.lengthSquared() < 1e-4 ? new Vec3d(1, 0, 0) : toward.normalize());
        WAVES.of(world).add(wave);
        CoppercaDisplays.playSound(world, origin, "minecraft:entity.evoker.prepare_wololo", 2F, 0.8F);
        CoppercaDisplays.playSound(world, origin, "minecraft:item.bucket.empty", 2F, 0.6F);
    }

    static void tick(ServerWorld world) {
        Iterator<Wave> it = WAVES.of(world).iterator();
        while (it.hasNext()) {
            Wave wave = it.next();
            wave.arena = PupilArena.ofOwner(wave.pupil);
            if (SavedList.waits(world, wave.pupil) || wave.arena == null) {
                continue;
            }
            if (wave.loaded) {
                wave.loaded = false;
                for (int offset = -HALF_WIDTH; offset <= HALF_WIDTH; offset++) {
                    wave.parts.add(part(world, wave.at(offset)));
                }
            }
            if (!step(world, wave)) {
                wave.parts.forEach(id -> CoppercaDisplays.discard(world, id));
                it.remove();
            }
        }
    }

    // One tick of a wave; false once it has rolled off the circle.
    private static boolean step(ServerWorld world, Wave wave) {
        int age = ++wave.age;
        if (age < WARN) { // the water gathers at its feet
            CoppercaDisplays.particle(world, ParticleTypes.SPLASH, wave.origin.x, wave.origin.y + 0.2, wave.origin.z, 10, 0.8, 0.1, 0.8, 0.1);
            if (age % 4 == 1) {
                mark(world, wave);
            }
            return true;
        }
        if (age == WARN) {
            for (int offset = -HALF_WIDTH; offset <= HALF_WIDTH; offset++) {
                wave.parts.add(part(world, wave.at(offset)));
            }
            CoppercaDisplays.playSound(world, wave.origin, "minecraft:entity.player.splash.high_speed", 2F, 0.8F);
        }
        wave.travelled += SPEED;
        if (wave.arena.horizontalDistance(wave.at(0)) > wave.arena.radius + 0.5) {
            return false;
        }
        for (int offset = -HALF_WIDTH; offset <= HALF_WIDTH; offset++) {
            Vec3d pos = wave.at(offset);
            CoppercaDisplays.move(world, wave.parts.get(offset + HALF_WIDTH), pos);
            if (age % 2 == 0) {
                CoppercaDisplays.particle(world, ParticleTypes.SPLASH, pos.x, pos.y + HEIGHT, pos.z, 3, 0.4, 0.1, 0.4, 0.05);
            }
        }
        Entity pupil = world.getEntity(wave.pupil);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, wave.at(0), HALF_WIDTH + 2)) {
            Vec3d rel = player.getPos().subtract(wave.origin);
            double sideways = rel.dotProduct(wave.side), along = rel.dotProduct(wave.dir) + CURVE * sideways * sideways;
            if (wave.hit.contains(player.getUuid()) || Math.abs(sideways) > HALF_WIDTH + 0.6 || Math.abs(along - wave.travelled) > THICKNESS
                    || player.getY() > wave.origin.y + HEIGHT - 0.1 || player.getY() < wave.origin.y - 1) {
                continue;
            }
            wave.hit.add(player.getUuid());
            player.damage(world, pupil instanceof LivingEntity living ? world.getDamageSources().mobAttack(living) : world.getDamageSources().magic(), DAMAGE);
            Frozen.freeze(player, FREEZE_TICKS);
            CoppercaDisplays.particle(world, ParticleTypes.SPLASH, player.getX(), player.getBodyY(0.5), player.getZ(), 30, 0.4, 0.6, 0.4, 0.2);
        }
        return true;
    }

    private static UUID part(ServerWorld world, Vec3d at) {
        return CoppercaDisplays.summonBlock(world, at, WATER, PupilBoss.FX_TAG, new float[] {1.1F, HEIGHT, 1.1F}, new float[] {-0.55F, 0, -0.55F});
    }

    // Its whole path over the circle, curved like the wave.
    private static void mark(ServerWorld world, Wave wave) {
        for (double along = 1; along <= wave.arena.radius * 2 + 4; along += MARK_STEP) {
            for (int offset = -HALF_WIDTH; offset <= HALF_WIDTH; offset++) {
                Vec3d pos = wave.origin.add(wave.dir.multiply(along - CURVE * offset * offset)).add(wave.side.multiply(offset));
                if (wave.arena.horizontalDistance(pos) <= wave.arena.radius) {
                    CoppercaDisplays.particle(world, PATH, pos.x, pos.y + 0.15, pos.z, 1, 0.2, 0, 0.2, 0);
                }
            }
        }
    }

    static void clear(ServerWorld world, UUID pupil) {
        WAVES.of(world).removeIf(wave -> {
            if (wave.pupil.equals(pupil)) {
                wave.parts.forEach(id -> CoppercaDisplays.discard(world, id));
                return true;
            }
            return false;
        });
    }
}
