package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceHand;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Phase 5: every hand the players break comes back a second later as a giant hand of ice with no arm, floating round the arena high over
// the floor, palm to the middle. They are the ones that throw the giant ice blocks (IllusionerThrow): one of them conjures a block in its
// palm, draws back and flings it at a player; the more of them, the sooner the next throw (8s with one, 0.6s less per hand, 2.5s at least).
// They can't be hurt and go with the fight.
final class IllusionerFloatingHands {

    private static final double ORBIT = 0.72, HEIGHT = 15, BOB = 1.5, SPEED = 0.008; // share of the arena's radius, over the floor, radians a tick
    private static final int APPEAR = 20, STEP = 4;                                  // ice gathers first; re-posed every STEP ticks
    private static final int THROW_EVERY = 160, THROW_LESS = 12, THROW_MIN = 50;
    private static final int GATHER = 10, HOLD = 44, WIND = 8, RELEASE = 5, FOLLOW = 16;
    private static final int WOUND = GATHER + HOLD, FLUNG = WOUND + WIND, DONE = FLUNG + RELEASE + FOLLOW;
    private static final double BACK = 3, FORWARD = 6, OPEN = 0.3, HOLDING = 0.45;   // blocks drawn back / flung in; finger curl
    private static final Vec3d UP = new Vec3d(0, 1, 0);

    private static final class Hand {
        final double way;      // which way round it drifts
        double angle;
        PupilIceHand.Rig rig;  // null while the ice gathers
        UUID block;            // the ice block in its palm
        int age = -APPEAR, throwAge = -1;

        Hand(double angle, double way) {
            this.angle = angle;
            this.way = way;
        }
    }

    static final class Hands {
        private final List<Hand> hands = new ArrayList<>();
        private int next = THROW_EVERY / 2;
    }

    // Ticks to the next throw, -1 with no hands (debug overlay).
    static int throwLeft(Hands hands) {
        return hands.hands.isEmpty() ? -1 : hands.next;
    }

    // A hand was broken at this angle round the arena: it comes back floating there.
    static void spawn(ServerWorld world, Hands hands, double angle) {
        hands.hands.add(new Hand(angle, world.getRandom().nextBoolean() ? 1 : -1));
    }

    // Every tick of phase 5.
    static void tick(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, Hands hands) {
        if (!hands.hands.isEmpty() && --hands.next <= 0) {
            List<Hand> idle = hands.hands.stream().filter(hand -> hand.rig != null && hand.throwAge < 0).toList();
            if (!idle.isEmpty()) {
                idle.get(world.getRandom().nextInt(idle.size())).throwAge = 0;
                hands.next = Math.max(THROW_MIN, THROW_EVERY - THROW_LESS * hands.hands.size());
            }
        }
        for (Hand hand : hands.hands) {
            tick(world, boss, fight, hand);
        }
    }

    private static void tick(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, Hand hand) {
        int age = hand.age++;
        PupilArena arena = fight.arena;
        Vec3d out = new Vec3d(Math.cos(hand.angle), 0, Math.sin(hand.angle));
        if (age < 0) { // ice gathers where it will appear
            IllusionerGiantCubes.gather(world, palm(arena, hand, out, 0), (age + APPEAR) / (double) APPEAR);
            return;
        }
        if (hand.rig == null) {
            Vec3d at = palm(arena, hand, out, 0);
            hand.rig = new PupilIceHand.Rig(world, at, out.negate(), IllusionerArms.SCALE, IllusionerBoss.FX_TAG).handOnly(world);
            pose(world, hand, out, at, 1);
            IllusionerGiantCubes.flash(world, at);
            CoppercaDisplays.playSound(world, at, "minecraft:entity.illusioner.mirror_move", 4F, 0.5F);
            CoppercaDisplays.playSound(world, at, "minecraft:block.amethyst_block.break", 4F, 0.5F);
            return;
        }
        int t = hand.throwAge;
        if (t < 0) {
            hand.angle += hand.way * SPEED; // it holds still while it throws
        } else {
            hand.throwAge = t + 1 > DONE ? -1 : t + 1;
        }
        Vec3d palm = palm(arena, hand, out, lunge(t)), held = palm.subtract(out.multiply(IllusionerThrow.SIZE / 2 + 0.4)); // the block sits against the palm
        int step = t >= WOUND ? 1 : STEP;
        if (age % step == 0) {
            pose(world, hand, out, palm, step);
        }
        if (t >= 0 && t < GATHER) {
            IllusionerGiantCubes.gather(world, held, t / (double) GATHER);
        } else if (t == GATHER) {
            hand.block = IllusionerThrow.conjure(world, held);
        } else if (t == WOUND) {
            CoppercaDisplays.playSound(world, palm, "minecraft:entity.evoker.prepare_attack", 3F, 0.5F);
        } else if (t == FLUNG && hand.block != null) { // flung forward, the block let go
            IllusionerThrow.hurl(world, boss, fight, hand.block, held);
            hand.block = null;
        }
        if (hand.block != null) {
            IllusionerThrow.hold(world, hand.block, held);
        }
        if (age % 6 == 0) {
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, palm.x, palm.y, palm.z, 4, 2, 2, 2, 0.01);
        }
    }

    // Where the palm's middle is: on its orbit, bobbing, 'lunge' blocks towards the arena's middle.
    private static Vec3d palm(PupilArena arena, Hand hand, Vec3d out, double lunge) {
        return arena.surface(arena.centre.x, arena.centre.z).add(out.multiply(arena.radius * ORBIT - lunge))
                .add(0, HEIGHT + Math.sin(hand.age * 0.05 + hand.angle) * BOB, 0);
    }

    // Blocks towards the middle at throw age t: drawn back, flung forward, then back to its orbit.
    private static double lunge(int t) {
        if (t < WOUND) {
            return 0;
        }
        if (t < FLUNG) {
            return -BACK * CoppercaDisplays.smooth((t - WOUND + 1) / (double) WIND);
        }
        if (t < FLUNG + RELEASE) {
            return -BACK + (BACK + FORWARD) * (t - FLUNG + 1) / RELEASE;
        }
        return FORWARD * (1 - CoppercaDisplays.smooth((t - FLUNG - RELEASE + 1) / (double) FOLLOW));
    }

    // Fingers up, palm to the middle, gliding to the spot over 'duration' ticks.
    private static void pose(ServerWorld world, Hand hand, Vec3d out, Vec3d palm, int duration) {
        hand.rig.turn(UP.subtract(out.multiply(0.2)).normalize(), new Vec3d(-out.z, 0, out.x));
        hand.rig.curl(world, hand.block != null ? HOLDING : OPEN, duration);
        hand.rig.move(world, hand.rig.holding(palm), duration);
    }

    static void clear(ServerWorld world, Hands hands) {
        for (Hand hand : hands.hands) {
            if (hand.rig != null) {
                hand.rig.discard(world);
            }
            CoppercaDisplays.discard(world, hand.block);
        }
        hands.hands.clear();
    }
}
