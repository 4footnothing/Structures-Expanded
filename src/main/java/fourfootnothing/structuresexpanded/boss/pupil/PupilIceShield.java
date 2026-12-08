package fourfootnothing.structuresexpanded.boss.pupil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.golem.GolemBlast;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Phase 1 of the Illusioner's Pupil: ice cubes circle it and nothing hurts it. Every 10s the cubes gather above its head into a
// big ice ball, thrown at a player; where it lands the circle blasts up (damage, Slowness II + Weakness II 3s, launch). The ball lies there 10s and the Pupil,
// shieldless, takes double damage; then the cubes rip out of the ground and fly back around it.
final class PupilIceShield {

    private static final BlockState ICE = Blocks.ICE.getDefaultState();
    private static final BlockStateParticleEffect ICE_BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, ICE);
    private static final int CUBES = 10;
    private static final float CUBE_SIZE = 0.6F, BALL_SIZE = 2.6F;
    private static final double ORBIT_RADIUS = 1.5, SPIN = 0.12;
    private static final int UP_TICKS = 200, FORM_TICKS = 20, FLIGHT_TICKS = 24, DOWN_TICKS = 200, RETURN_TICKS = 20;
    private static final double ARC = 6;
    private static final double BLAST_RADIUS = 4.5;
    private static final float BLAST_DAMAGE = 10;
    private static final int SLAM_EFFECT_TICKS = 60; // Slowness II + Weakness II

    enum State { UP, FORMING, FLYING, DOWN, RETURNING }

    static final class Shield { // kept in the Pupil's saved fight; its cubes / ball are made again on load (restore)
        static final Codec<Shield> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.xmap(State::valueOf, State::name).fieldOf("state").forGetter(s -> s.state),
                Codec.INT.fieldOf("age").forGetter(s -> s.age),
                Codec.DOUBLE.fieldOf("angle").forGetter(s -> s.angle),
                Vec3d.CODEC.listOf().fieldOf("from").forGetter(s -> s.from),
                Vec3d.CODEC.optionalFieldOf("ball_from").forGetter(s -> Optional.ofNullable(s.ballFrom)),
                Vec3d.CODEC.optionalFieldOf("ball_to").forGetter(s -> Optional.ofNullable(s.ballTo))
        ).apply(instance, (state, age, angle, from, ballFrom, ballTo) -> {
            Shield s = new Shield();
            s.state = state;
            s.age = age;
            s.angle = angle;
            s.from.addAll(from);
            s.ballFrom = ballFrom.orElse(null);
            s.ballTo = ballTo.orElse(null);
            return s;
        }));

        final List<UUID> cubes = new ArrayList<>();
        final List<Vec3d> from = new ArrayList<>(); // where each cube started its current move
        UUID ball;
        Vec3d ballFrom, ballTo;
        State state = State.UP;
        int age;
        double angle;
    }

    // The cubes appear around the Pupil.
    static Shield create(ServerWorld world, MobEntity pupil) {
        Shield shield = new Shield();
        for (int i = 0; i < CUBES; i++) {
            shield.cubes.add(cube(world, orbit(pupil, i, 0)));
        }
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:block.glass.place", 1.5F, 0.6F);
        CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:entity.evoker.prepare_summon", 1.5F, 1.2F);
        return shield;
    }

    // Read from a save: its cubes (or the ball) where they were.
    static void restore(ServerWorld world, MobEntity pupil, Shield shield) {
        if (shield.state == State.FLYING || shield.state == State.DOWN) {
            shield.ball = ball(world, shield.state == State.DOWN || shield.ballFrom == null ? shield.ballTo.add(0, BALL_SIZE / 2, 0) : shield.ballFrom);
            return;
        }
        for (int i = 0; i < CUBES; i++) {
            shield.cubes.add(cube(world, shield.state != State.UP && i < shield.from.size() ? shield.from.get(i) : orbit(pupil, i, shield.angle)));
        }
    }

    private static UUID ball(ServerWorld world, Vec3d at) {
        return CoppercaDisplays.summonBlock(world, at, ICE, PupilBoss.FX_TAG,
                CoppercaDisplays.transform(new float[] {BALL_SIZE, BALL_SIZE, BALL_SIZE}, CoppercaDisplays.centred(BALL_SIZE, 0), 0), 1);
    }

    // Shieldless: the ball is being made, thrown or lies on the ground (double damage while it lies there).
    static boolean isOpen(Shield shield) {
        return shield.state == State.FORMING || shield.state == State.FLYING || shield.state == State.DOWN;
    }

    static boolean isDown(Shield shield) {
        return shield.state == State.DOWN;
    }

    static void tick(ServerWorld world, MobEntity pupil, Shield shield, PupilArena arena) {
        shield.age++;
        shield.angle += SPIN;
        switch (shield.state) {
            case UP -> {
                moveCubes(world, pupil, shield, 1);
                if (shield.age >= UP_TICKS) {
                    next(shield, State.FORMING);
                    remember(world, shield);
                    CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:entity.evoker.prepare_attack", 2F, 0.7F);
                }
            }
            case FORMING -> {
                double t = CoppercaDisplays.smooth(Math.min(1, shield.age / (double) FORM_TICKS));
                Vec3d top = gather(pupil);
                for (int i = 0; i < shield.cubes.size(); i++) {
                    CoppercaDisplays.move(world, shield.cubes.get(i), shield.from.get(i).lerp(top, t));
                }
                if (shield.age >= FORM_TICKS) {
                    shield.cubes.forEach(id -> CoppercaDisplays.discard(world, id));
                    shield.cubes.clear();
                    shield.ball = ball(world, top);
                    CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, top.x, top.y, top.z, 30, 0.8, 0.8, 0.8, 0.05);
                    CoppercaDisplays.playSound(world, top, "minecraft:block.glass.place", 2F, 0.5F);
                    ServerPlayerEntity target = PupilBoss.target(world, pupil, arena);
                    shield.ballFrom = top;
                    shield.ballTo = target != null ? arena.surface(target.getX(), target.getZ()) : arena.surface(arena.centre.x + 8, arena.centre.z);
                    next(shield, State.FLYING);
                    CoppercaDisplays.playSound(world, top, "minecraft:entity.snowball.throw", 2F, 0.5F);
                }
            }
            case FLYING -> {
                double t = Math.min(1, shield.age / (double) FLIGHT_TICKS);
                Vec3d pos = shield.ballFrom.lerp(shield.ballTo, t).add(0, Math.sin(Math.PI * t) * ARC + BALL_SIZE / 2 * t, 0);
                CoppercaDisplays.move(world, shield.ball, pos);
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 3, 0.5, 0.5, 0.5, 0.01);
                if (shield.age >= FLIGHT_TICKS) {
                    slam(world, pupil, shield.ballTo);
                    next(shield, State.DOWN);
                }
            }
            case DOWN -> {
                if (shield.age % 10 == 0) {
                    Vec3d ball = shield.ballTo.add(0, BALL_SIZE / 2, 0);
                    CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, ball.x, ball.y, ball.z, 4, 1, 1, 1, 0.01);
                    CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pupil.getX(), pupil.getBodyY(0.5), pupil.getZ(), 4, 0.4, 0.6, 0.4, 0.01); // its shield is gone
                }
                if (shield.age >= DOWN_TICKS) {
                    Vec3d ball = shield.ballTo.add(0, BALL_SIZE / 2, 0);
                    CoppercaDisplays.discard(world, shield.ball);
                    shield.ball = null;
                    for (int i = 0; i < CUBES; i++) {
                        shield.cubes.add(cube(world, ball));
                    }
                    remember(world, shield);
                    CoppercaDisplays.particle(world, ICE_BITS, ball.x, ball.y, ball.z, 30, 0.8, 0.6, 0.8, 0.2);
                    CoppercaDisplays.playSound(world, ball, "minecraft:block.glass.break", 2F, 0.6F);
                    next(shield, State.RETURNING);
                }
            }
            case RETURNING -> {
                moveCubes(world, pupil, shield, CoppercaDisplays.smooth(Math.min(1, shield.age / (double) RETURN_TICKS)));
                if (shield.age >= RETURN_TICKS) {
                    next(shield, State.UP);
                    CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:block.glass.place", 1.5F, 0.8F);
                }
            }
        }
    }

    // Gone for good (phase 2, death, reset): the cubes and ball burst.
    static void shatter(ServerWorld world, Shield shield) {
        for (UUID id : shield.cubes) {
            if (world.getEntity(id) != null) {
                Vec3d pos = world.getEntity(id).getPos();
                CoppercaDisplays.particle(world, ICE_BITS, pos.x, pos.y, pos.z, 6, 0.2, 0.2, 0.2, 0.15);
            }
            CoppercaDisplays.discard(world, id);
        }
        shield.cubes.clear();
        if (shield.ball != null && world.getEntity(shield.ball) != null) {
            Vec3d pos = world.getEntity(shield.ball).getPos();
            CoppercaDisplays.particle(world, ICE_BITS, pos.x, pos.y, pos.z, 30, 1, 1, 1, 0.2);
            CoppercaDisplays.playSound(world, pos, "minecraft:block.glass.break", 2F, 0.7F);
        }
        CoppercaDisplays.discard(world, shield.ball);
        shield.ball = null;
    }

    // The ball hits: the circle around it blasts up and throws everyone near it.
    private static void slam(ServerWorld world, LivingEntity pupil, Vec3d at) {
        CoppercaDisplays.playSound(world, at, "minecraft:entity.generic.explode", 2F, 0.7F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 2F, 0.5F);
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 4, 1, 0.3, 1, 0);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 0.5, at.z, 60, 2.5, 0.5, 2.5, 0.15);
        RaverphalasRoar.popAround(world, BlockPos.ofFloored(at.x, at.y - 1, at.z), (int) BLAST_RADIUS);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, at, BLAST_RADIUS)) {
            player.damage(world, world.getDamageSources().mobAttack(pupil), BLAST_DAMAGE);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, SLAM_EFFECT_TICKS, 1));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, SLAM_EFFECT_TICKS, 1));
        }
        GolemBlast.push(world, at, BLAST_RADIUS + 1, 1.2, 0.9);
    }

    private static void next(Shield shield, State state) {
        shield.state = state;
        shield.age = 0;
    }

    // Each cube's position now, as the start of a move.
    private static void remember(ServerWorld world, Shield shield) {
        shield.from.clear();
        for (UUID id : shield.cubes) {
            shield.from.add(world.getEntity(id) != null ? world.getEntity(id).getPos() : Vec3d.ZERO);
        }
    }

    // t = 1: on their orbit; less: still flying from where they started.
    private static void moveCubes(ServerWorld world, MobEntity pupil, Shield shield, double t) {
        for (int i = 0; i < shield.cubes.size(); i++) {
            Vec3d orbit = orbit(pupil, i, shield.angle);
            CoppercaDisplays.move(world, shield.cubes.get(i), t >= 1 || i >= shield.from.size() ? orbit : shield.from.get(i).lerp(orbit, t));
        }
    }

    private static UUID cube(ServerWorld world, Vec3d pos) {
        return CoppercaDisplays.summonBlock(world, pos, ICE, PupilBoss.FX_TAG,
                CoppercaDisplays.transform(new float[] {CUBE_SIZE, CUBE_SIZE, CUBE_SIZE}, CoppercaDisplays.centred(CUBE_SIZE, 0), 0), 2);
    }

    // Two rings of cubes around its body, turning.
    private static Vec3d orbit(MobEntity pupil, int index, double angle) {
        double a = angle * (index % 2 == 0 ? 1 : -1) + index * 2 * Math.PI / CUBES;
        return pupil.getPos().add(Math.cos(a) * ORBIT_RADIUS, index % 2 == 0 ? 0.5 : 1.5, Math.sin(a) * ORBIT_RADIUS);
    }

    private static Vec3d gather(MobEntity pupil) {
        return pupil.getPos().add(0, pupil.getHeight() + 2.2, 0);
    }
}
