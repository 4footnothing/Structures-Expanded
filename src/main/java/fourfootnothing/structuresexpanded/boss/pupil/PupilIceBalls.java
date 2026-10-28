package fourfootnothing.structuresexpanded.boss.pupil;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

// Phases 2-3 of the Illusioner's Pupil, every 14s: 4 ice balls form above it, then shoot out at and around the nearest player.
// Each one bursts where it lands (damage around it) into 6 little ice balls that scatter and sting.
final class PupilIceBalls {

    private static final int BALLS = 4, SHARDS = 6, GATHER = 16, FLIGHT = 22;
    private static final float BALL_SIZE = 1.1F, SHARD_SIZE = 0.35F, SPIN = 0.3F;
    private static final double GRAVITY = 0.05, SHARD_GRAVITY = 0.06, SPREAD = 5, BURST_RADIUS = 2.5, RING = 1.4;
    private static final float BALL_DAMAGE = 6, BURST_DAMAGE = 4, SHARD_DAMAGE = 3;
    private static final BlockState BALL = Blocks.PACKED_ICE.getDefaultState(), SHARD = Blocks.ICE.getDefaultState();
    private static final BlockStateParticleEffect BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, BALL);

    private static final class Volley {
        final ServerWorld world;
        final UUID pupil;
        final PupilArena arena;
        final List<UUID> balls = new ArrayList<>();
        int age;

        Volley(ServerWorld world, UUID pupil, PupilArena arena) {
            this.world = world;
            this.pupil = pupil;
            this.arena = arena;
        }
    }

    private static final List<Volley> VOLLEYS = new ArrayList<>();

    static void start(ServerWorld world, MobEntity pupil, PupilArena arena) {
        Volley volley = new Volley(world, pupil.getUuid(), arena);
        for (int i = 0; i < BALLS; i++) {
            volley.balls.add(BossProjectiles.summonBlock(world, ringSpot(pupil, i, 0), BALL, BALL_SIZE));
        }
        VOLLEYS.add(volley);
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:entity.evoker.prepare_summon", 2F, 1.4F);
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:block.glass.place", 2F, 0.6F);
    }

    static void tick(ServerWorld world) {
        Iterator<Volley> it = VOLLEYS.iterator();
        while (it.hasNext()) {
            Volley volley = it.next();
            if (volley.world != world) {
                continue;
            }
            if (!(world.getEntity(volley.pupil) instanceof MobEntity pupil) || !pupil.isAlive()) {
                volley.balls.forEach(id -> CoppercaDisplays.discard(world, id));
                it.remove();
                continue;
            }
            int age = ++volley.age;
            for (int i = 0; i < volley.balls.size(); i++) { // circling above its head while they form
                CoppercaDisplays.move(world, volley.balls.get(i), ringSpot(pupil, i, age * 0.2));
            }
            if (age < GATHER) {
                continue;
            }
            launch(world, pupil, volley);
            it.remove();
        }
    }

    // The first flies straight at the player, the others land around them.
    private static void launch(ServerWorld world, MobEntity pupil, Volley volley) {
        ServerPlayerEntity target = PupilBoss.target(world, pupil, volley.arena);
        Vec3d aim = target != null ? target.getPos() : pupil.getPos();
        UUID owner = pupil.getUuid();
        for (int i = 0; i < volley.balls.size(); i++) {
            UUID ball = volley.balls.get(i);
            Entity display = world.getEntity(ball);
            if (display == null) {
                continue;
            }
            double angle = world.getRandom().nextDouble() * Math.PI * 2, offset = i == 0 ? 0 : 2 + world.getRandom().nextDouble() * (SPREAD - 2);
            Vec3d to = PupilBoss.inside(volley.arena, aim.add(Math.cos(angle) * offset, 0, Math.sin(angle) * offset));
            Vec3d from = display.getPos();
            BossProjectiles.launch(world, ball, true, BALL_SIZE, SPIN, from, BossProjectiles.aim(from, to, FLIGHT, GRAVITY), GRAVITY,
                    (w, player, impact) -> player.damage(w, source(w, owner), BALL_DAMAGE),
                    (w, impact) -> burst(w, owner, impact));
        }
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:entity.snowball.throw", 2F, 0.5F);
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:entity.evoker.cast_spell", 2F, 1.2F);
    }

    // A big ball lands: it bursts (damage around it) into little balls flying off in every direction.
    private static void burst(ServerWorld world, UUID owner, Vec3d at) {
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
            BossProjectiles.launch(world, BossProjectiles.summonBlock(world, from, SHARD, SHARD_SIZE), true, SHARD_SIZE, SPIN, from, velocity, SHARD_GRAVITY,
                    (w, player, impact) -> player.damage(w, source(w, owner), SHARD_DAMAGE),
                    (w, impact) -> CoppercaDisplays.particle(w, ParticleTypes.SNOWFLAKE, impact.x, impact.y + 0.2, impact.z, 4, 0.2, 0.1, 0.2, 0.03));
        }
    }

    private static DamageSource source(ServerWorld world, UUID owner) {
        return world.getEntity(owner) instanceof LivingEntity pupil ? world.getDamageSources().mobAttack(pupil) : world.getDamageSources().magic();
    }

    static void clear(ServerWorld world, UUID pupil) {
        VOLLEYS.removeIf(volley -> {
            if (volley.world == world && volley.pupil.equals(pupil)) {
                volley.balls.forEach(id -> CoppercaDisplays.discard(world, id));
                return true;
            }
            return false;
        });
    }

    static void clearAll() {
        VOLLEYS.clear(); // displays are swept as orphans
    }

    private static Vec3d ringSpot(MobEntity pupil, int index, double angle) {
        double a = angle + index * 2 * Math.PI / BALLS;
        return pupil.getPos().add(Math.cos(a) * RING, pupil.getHeight() + 1.2, Math.sin(a) * RING);
    }
}
