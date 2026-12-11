package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Phase 5, once its last hand is broken: it fights loose (hits do their normal damage) among copies of itself. It runs round the arena
// (moved here: its bow AI only shoots, and its pathing never moved it on the arena), two thirds of the way at a player, shooting its
// icicles and dashing away from anyone close (IllusionerDash). Runners (IllusionerClones copies) run the same way at the same speed, a
// third of the way at a player, and every 10s a ring of copies spins round each player (IllusionerDecoys). Copies are harmless and vanish
// when hit; a lost runner comes back out of it every 2s. Runners aren't saved: a loaded last stand makes them all again.
final class IllusionerLastStand {

    private static final int RUNNERS = 8, TOP_UP = 40, RINGS_EVERY = 200, MARK_EVERY = 2, MARK_FLAMES = 5;
    private static final double SPEED = 0.3, BOSS_CHASE = 2 / 3.0, RUNNER_CHASE = 1 / 3.0;

    static final class Runner {
        final UUID id;
        Vec3d goal;

        Runner(UUID id, Vec3d goal) {
            this.id = id;
            this.goal = goal;
        }
    }

    static void start(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        IllusionerArms.Arms arms = fight.arms;
        arms.loose = true;
        arms.guard = -1;
        boss.setAiDisabled(false);
        boss.setCustomNameVisible(true);
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:entity.illusioner.prepare_mirror", 5F, 0.6F);
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:entity.illusioner.ambient", 5F, 0.5F);
        arms.runnersUp = false; // the first tick makes them
    }

    // Every tick of its last stand (IllusionerArms.tickFive).
    static void tick(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        IllusionerArms.Arms arms = fight.arms;
        arms.runners.removeIf(runner -> world.getEntity(runner.id) == null); // hit: gone
        if (!arms.runnersUp) {
            arms.runnersUp = true;
            while (arms.runners.size() < RUNNERS && runner(world, boss, fight)) {
            }
            rings(world, boss, fight);
        } else if (arms.runners.size() < RUNNERS && arms.age % TOP_UP == 0) {
            runner(world, boss, fight);
        }
        if (arms.age % RINGS_EVERY == 0) {
            rings(world, boss, fight);
        }
        for (Runner runner : arms.runners) {
            if (world.getEntity(runner.id) instanceof MobEntity copy && run(world, fight, copy, runner.goal, true)) {
                runner.goal = goal(world, fight, RUNNER_CHASE);
            }
        }
        if (fight.dash == null) { // a dash moves it itself
            if (arms.goal == null || run(world, fight, boss, arms.goal, false)) {
                arms.goal = goal(world, fight, BOSS_CHASE);
            }
        }
        if (arms.age % MARK_EVERY == 0) {
            mark(world, boss, arms.age);
        }
    }

    // The real one's mark, so it can be told from its copies: a turning ring of soul flames over its head (forced: seen across the arena).
    private static void mark(ServerWorld world, MobEntity boss, int age) {
        double y = boss.getY() + boss.getHeight() + 0.45;
        for (int i = 0; i < MARK_FLAMES; i++) {
            double angle = age * 0.2 + i * Math.PI * 2 / MARK_FLAMES;
            CoppercaDisplays.forcedParticle(world, ParticleTypes.SOUL_FIRE_FLAME, boss.getX() + Math.cos(angle) * 0.45, y, boss.getZ() + Math.sin(angle) * 0.45, 1, 0, 0, 0, 0);
        }
    }

    // One step towards the goal (facing that way, or for it its target: its AI turns it). True once it's there.
    private static boolean run(ServerWorld world, IllusionerBoss.Fight fight, MobEntity mob, Vec3d goal, boolean turn) {
        Vec3d at = mob.getPos(), to = new Vec3d(goal.x - at.x, 0, goal.z - at.z);
        if (to.lengthSquared() < 1) {
            return true;
        }
        Vec3d step = to.normalize().multiply(SPEED), next = fight.arena.surface(at.x + step.x, at.z + step.z);
        mob.setVelocity(Vec3d.ZERO);
        if (!turn) {
            mob.setPosition(next);
            return false;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-step.x, step.z));
        mob.refreshPositionAndAngles(next.x, next.y, next.z, yaw, 0);
        mob.setHeadYaw(yaw);
        mob.setBodyYaw(yaw);
        return false;
    }

    // A runner out of it, off to somewhere on the arena. False if none could be made.
    private static boolean runner(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Entity copy = IllusionerClones.copy(world, boss, boss.getPos(), boss.getYaw());
        if (copy == null) {
            return false;
        }
        fight.arms.runners.add(new Runner(copy.getUuid(), goal(world, fight, RUNNER_CHASE)));
        return true;
    }

    private static void rings(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        for (ServerPlayerEntity player : IllusionerBoss.fighters(world, fight)) {
            IllusionerDecoys.ring(world, boss, fight, player);
        }
    }

    // Next to a player of the fight ('chase' of the time), else anywhere on the arena.
    private static Vec3d goal(ServerWorld world, IllusionerBoss.Fight fight, double chase) {
        Random random = world.getRandom();
        List<ServerPlayerEntity> players = IllusionerBoss.fighters(world, fight);
        if (!players.isEmpty() && random.nextDouble() < chase) {
            Vec3d near = players.get(random.nextInt(players.size())).getPos().add(random.nextDouble() * 6 - 3, 0, random.nextDouble() * 6 - 3);
            return IllusionerBoss.inside(fight.arena, near, 3);
        }
        double angle = random.nextDouble() * Math.PI * 2, distance = Math.sqrt(random.nextDouble()) * (fight.arena.radius - 4);
        return fight.arena.surface(fight.arena.centre.x + Math.cos(angle) * distance, fight.arena.centre.z + Math.sin(angle) * distance);
    }

    static void clear(ServerWorld world, IllusionerArms.Arms arms) {
        for (Runner runner : arms.runners) {
            Entity copy = world.getEntity(runner.id);
            if (copy != null) {
                IllusionerClones.poof(world, copy.getPos());
                copy.discard();
            }
        }
        arms.runners.clear();
    }

    private IllusionerLastStand() {
    }
}
