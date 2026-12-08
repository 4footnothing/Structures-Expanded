package fourfootnothing.structuresexpanded.boss.pupil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

// Phases 2-3 of the Illusioner's Pupil, every 14s: 4 ice balls form above it, then shoot out at and around the nearest player.
// Each one bursts where it lands (damage around it) into 6 little ice balls that scatter and sting. Forming balls are saved with the
// world, flying ones are saved throws.
final class PupilIceBalls {

    private static final int BALLS = 4, SHARDS = 6, GATHER = 16, FLIGHT = 22;
    private static final float BALL_SIZE = 1.1F, SHARD_SIZE = 0.35F, SPIN = 0.3F;
    private static final double GRAVITY = 0.05, SHARD_GRAVITY = 0.06, SPREAD = 5, BURST_RADIUS = 2.5, RING = 1.4;
    private static final float BALL_DAMAGE = 6, BURST_DAMAGE = 4, SHARD_DAMAGE = 3;
    private static final BlockState BALL = Blocks.PACKED_ICE.getDefaultState(), SHARD = Blocks.ICE.getDefaultState();
    private static final BlockStateParticleEffect BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, BALL);

    private static final class Volley {
        static final Codec<Volley> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("pupil").forGetter(v -> v.pupil),
                Codec.INT.fieldOf("age").forGetter(v -> v.age)
        ).apply(instance, (pupil, age) -> {
            Volley v = new Volley(pupil);
            v.age = age;
            return v;
        }));

        final UUID pupil;
        final List<UUID> balls = new ArrayList<>(); // empty: read from a save, made again
        int age;

        Volley(UUID pupil) {
            this.pupil = pupil;
        }
    }

    private static final SavedList<Volley> VOLLEYS = new SavedList<>("pupil_ice_balls", Volley.CODEC);
    private static final BossProjectiles.Kind THROWN = BossProjectiles.kind("pupil_ice_ball",
            (world, owner, player, impact, data) -> player.damage(world, source(world, owner), BALL_DAMAGE), PupilIceBalls::burst);
    private static final BossProjectiles.Kind SHARD_THROWN = BossProjectiles.kind("pupil_ice_shard",
            (world, owner, player, impact, data) -> player.damage(world, source(world, owner), SHARD_DAMAGE),
            (world, owner, impact, data) -> CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, impact.x, impact.y + 0.2, impact.z, 4, 0.2, 0.1, 0.2, 0.03));

    static void register() { // loads the saved list's type and throw kinds at startup
    }

    static void start(ServerWorld world, MobEntity pupil, PupilArena arena) {
        Volley volley = new Volley(pupil.getUuid());
        for (int i = 0; i < BALLS; i++) {
            volley.balls.add(BossProjectiles.summonBlock(world, ringSpot(pupil, i, 0), BALL, BALL_SIZE));
        }
        VOLLEYS.of(world).add(volley);
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:entity.evoker.prepare_summon", 2F, 1.4F);
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:block.glass.place", 2F, 0.6F);
    }

    static void tick(ServerWorld world) {
        Iterator<Volley> it = VOLLEYS.of(world).iterator();
        while (it.hasNext()) {
            Volley volley = it.next();
            PupilArena arena = PupilArena.ofOwner(volley.pupil);
            if (SavedList.waits(world, volley.pupil) || arena == null) {
                continue;
            }
            if (!(world.getEntity(volley.pupil) instanceof MobEntity pupil) || !pupil.isAlive()) {
                volley.balls.forEach(id -> CoppercaDisplays.discard(world, id));
                it.remove();
                continue;
            }
            if (volley.balls.isEmpty()) {
                for (int i = 0; i < BALLS; i++) {
                    volley.balls.add(BossProjectiles.summonBlock(world, ringSpot(pupil, i, volley.age * 0.2), BALL, BALL_SIZE));
                }
            }
            int age = ++volley.age;
            for (int i = 0; i < volley.balls.size(); i++) { // circling above its head while they form
                CoppercaDisplays.move(world, volley.balls.get(i), ringSpot(pupil, i, age * 0.2));
            }
            if (age < GATHER) {
                continue;
            }
            launch(world, pupil, volley, arena);
            it.remove();
        }
    }

    // The first flies straight at the player, the others land around them.
    private static void launch(ServerWorld world, MobEntity pupil, Volley volley, PupilArena arena) {
        ServerPlayerEntity target = PupilBoss.target(world, pupil, arena);
        Vec3d aim = target != null ? target.getPos() : pupil.getPos();
        for (int i = 0; i < volley.balls.size(); i++) {
            UUID ball = volley.balls.get(i);
            Entity display = world.getEntity(ball);
            if (display == null) {
                continue;
            }
            double angle = world.getRandom().nextDouble() * Math.PI * 2, offset = i == 0 ? 0 : 2 + world.getRandom().nextDouble() * (SPREAD - 2);
            Vec3d to = PupilBoss.inside(arena, aim.add(Math.cos(angle) * offset, 0, Math.sin(angle) * offset));
            Vec3d from = display.getPos();
            BossProjectiles.launch(world, THROWN, pupil, new NbtCompound(), ball, BALL_SIZE, SPIN, from, BossProjectiles.aim(from, to, FLIGHT, GRAVITY), GRAVITY, false);
        }
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:entity.snowball.throw", 2F, 0.5F);
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:entity.evoker.cast_spell", 2F, 1.2F);
    }

    // A big ball lands: it bursts (damage around it) into little balls flying off in every direction.
    private static void burst(ServerWorld world, Entity owner, Vec3d at, NbtCompound data) {
        CoppercaDisplays.particle(world, BITS, at.x, at.y + 0.3, at.z, 20, 0.5, 0.3, 0.5, 0.15);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 0.3, at.z, 20, 0.8, 0.3, 0.8, 0.1);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 1.5F, 0.7F);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, at, BURST_RADIUS)) {
            player.damage(world, source(world, owner), BURST_DAMAGE);
        }
        Vec3d from = at.add(0, 0.4, 0);
        for (int i = 0; i < SHARDS; i++) {
            double angle = i * 2 * Math.PI / SHARDS + world.getRandom().nextDouble() * 0.5;
            Vec3d velocity = new Vec3d(Math.cos(angle) * 0.32, 0.35 + world.getRandom().nextDouble() * 0.15, Math.sin(angle) * 0.32);
            BossProjectiles.launch(world, SHARD_THROWN, owner, new NbtCompound(), BossProjectiles.summonBlock(world, from, SHARD, SHARD_SIZE), SHARD_SIZE, SPIN,
                    from, velocity, SHARD_GRAVITY, false);
        }
    }

    private static DamageSource source(ServerWorld world, Entity owner) {
        return owner instanceof LivingEntity pupil ? world.getDamageSources().mobAttack(pupil) : world.getDamageSources().magic();
    }

    static void clear(ServerWorld world, UUID pupil) {
        VOLLEYS.of(world).removeIf(volley -> {
            if (volley.pupil.equals(pupil)) {
                volley.balls.forEach(id -> CoppercaDisplays.discard(world, id));
                return true;
            }
            return false;
        });
    }

    private static Vec3d ringSpot(MobEntity pupil, int index, double angle) {
        double a = angle + index * 2 * Math.PI / BALLS;
        return pupil.getPos().add(Math.cos(a) * RING, pupil.getHeight() + 1.2, Math.sin(a) * RING);
    }
}
