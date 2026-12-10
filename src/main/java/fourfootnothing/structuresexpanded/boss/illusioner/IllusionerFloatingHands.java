package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.block.ArenaIceBlock;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceHand;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// Phase 5: when the players break a hand, its arm crumbles but the palm and fingers shoot up and become a giant hand of ice floating
// round the arena, outside its rim (clear of the arms still standing), palm to the middle. All of them drift the same way at the same
// speed, each in its own slot, so they never cross. They throw the giant ice blocks (IllusionerThrow): one conjures a block in its palm,
// draws back and flings it at a player; the more of them, the sooner the next throw (8s with one, 0.6s less per hand, 2.5s at least).
// Every 15s, once the last five are dead, one of them makes a fist, swoops in an arc into the middle of the arena turning palm down, rears
// up, slams five vindicators into the floor there (IllusionerVindicators), springs open to let them out and arcs back to its slot.
// Every 18s each hand also slams onto a player, like phase 4's arms: a circle of the floor round them turns to snow (the warning, 3s
// before it lands), the hand flies over it, winds up trembling and slams flat into it (everyone on the snow is hit and thrown).
// A hand does one of these at a time (idle). They can't be hurt and go with the fight.
// Saved in its fight (IllusionerArms): each hand made again at its pose, with the block in its palm.
final class IllusionerFloatingHands {

    private static final double OUTSIDE = 8, HEIGHT = 15, BOB = 1.5, SPEED = 0.008; // blocks past the rim, over the floor, radians a tick
    private static final double APART = 0.5;                                        // radians between two hands' slots at least
    private static final int RISE = 20, STEP = 4;                                   // ticks up from its broken arm; re-posed every STEP ticks
    private static final int THROW_EVERY = 160, THROW_LESS = 12, THROW_MIN = 50;
    private static final int GATHER = 10, HOLD = 44, WIND = 8, RELEASE = 5, FOLLOW = 16;
    private static final int WOUND = GATHER + HOLD, FLUNG = WOUND + WIND, DONE = FLUNG + RELEASE + FOLLOW;
    private static final double BACK = 3, FORWARD = 6, OPEN = 0.3, HOLDING = 0.45, FIST = 1; // blocks drawn back / flung in; finger curl
    private static final int CLENCH = 10, REACH = 26, HANG = 8, DROP = 5, REST = 16, RETURN = 34; // the vindicator slam
    private static final int OVER = CLENCH + REACH, DROPPED = OVER + HANG + DROP, LEAVE = DROPPED + REST, HOME = LEAVE + RETURN;
    private static final double APEX = 14, REAR = 5, ARC = 5, CLENCHED = 1.12, SPRUNG = -0.2; // over the middle, reared up further, the swoop's rise; curls
    private static final int POUND_EVERY = 360, POUND_FLY = 30, POUND_WARN = 60, POUND_DROP = 5, POUND_HOLD = 16, POUND_BACK = 34; // the slam on a player
    private static final int POUND_UP = POUND_WARN - POUND_DROP, POUND_LIFT = POUND_WARN + POUND_HOLD, POUND_DONE = POUND_LIFT + POUND_BACK;
    private static final double POUND_RADIUS = 5, POUND_HIGH = 15, POUND_BACKSET = 3; // the snow circle; the wind-up over it
    private static final float POUND_DAMAGE = 10;
    private static final BlockState SNOW = ArenaIceBlock.of(Blocks.SNOW_BLOCK.getDefaultState()), BITS = Blocks.PACKED_ICE.getDefaultState();
    private static final Vec3d UP = new Vec3d(0, 1, 0);

    private static final class Hand {
        static final Codec<Hand> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                PupilIceHand.Rig.State.CODEC.fieldOf("rig").forGetter(h -> h.rig != null ? h.rig.state() : h.saved),
                Codec.DOUBLE.fieldOf("angle").forGetter(h -> h.angle),
                Codec.BOOL.fieldOf("holding").forGetter(h -> h.block != null || h.holding),
                Codec.INT_STREAM.xmap(stream -> stream.toArray(), java.util.Arrays::stream).fieldOf("timers").forGetter(h -> new int[] {h.age, h.throwAge, h.slamAge, h.poundAge, h.poundIn}),
                Vec3d.CODEC.optionalFieldOf("pound_spot").forGetter(h -> Optional.ofNullable(h.spot)),
                BlockPos.CODEC.listOf().optionalFieldOf("snowed", List.of()).forGetter(h -> List.copyOf(h.snowed.keySet())),
                BlockState.CODEC.listOf().optionalFieldOf("under", List.of()).forGetter(h -> List.copyOf(h.snowed.values()))
        ).apply(instance, (rig, angle, holding, timers, spot, snowed, under) -> {
            Hand hand = new Hand(null, angle);
            hand.saved = rig;
            hand.holding = holding;
            if (timers.length >= 3) {
                hand.age = timers[0];
                hand.throwAge = timers[1];
                hand.slamAge = timers[2];
            }
            if (timers.length >= 5) {
                hand.poundAge = timers[3];
                hand.poundIn = timers[4];
            }
            hand.spot = spot.orElse(null);
            for (int i = 0; i < Math.min(snowed.size(), under.size()); i++) {
                hand.snowed.put(snowed.get(i), under.get(i));
            }
            return hand;
        }));

        PupilIceHand.Rig rig; // null: read from a save (saved), made again
        PupilIceHand.Rig.State saved;
        boolean holding;      // read from a save with a block in its palm
        double angle;
        UUID block; // the ice block in its palm
        int age, throwAge = -1, slamAge = -1, poundAge = -1, poundIn = POUND_EVERY;
        Vec3d spot;                                            // the floor spot its slam on a player lands on
        final Map<BlockPos, BlockState> snowed = new HashMap<>(); // that slam's snow circle: what was under it

        Hand(PupilIceHand.Rig rig, double angle) {
            this.rig = rig;
            this.angle = angle;
        }

        // Free for a new attack: risen and doing none (throw, vindicator slam, slam on a player).
        boolean idle() {
            return age >= RISE && throwAge < 0 && slamAge < 0 && poundAge < 0;
        }
    }

    static final class Hands {
        static final Codec<Hands> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Hand.CODEC.listOf().fieldOf("hands").forGetter(h -> h.hands),
                Codec.DOUBLE.fieldOf("way").forGetter(h -> h.way),
                Codec.INT.fieldOf("next").forGetter(h -> h.next)
        ).apply(instance, (list, way, next) -> {
            Hands hands = new Hands(way);
            hands.hands.addAll(list);
            hands.next = next;
            return hands;
        }));

        private final List<Hand> hands = new ArrayList<>();
        private final double way; // they all drift this way round
        private int next = THROW_EVERY / 2;

        Hands(double way) {
            this.way = way;
        }

        Hands() {
            this(Math.random() < 0.5 ? 1 : -1);
        }
    }

    // Read from a save: every hand again as it was, the block back in its palm.
    static void restore(ServerWorld world, Hands hands) {
        for (Hand hand : hands.hands) {
            if (hand.rig == null) {
                hand.rig = PupilIceHand.Rig.of(world, hand.saved, IllusionerBoss.FX_TAG);
                if (hand.holding) {
                    hand.block = IllusionerThrow.block(world, hand.rig.state().at().orElse(Vec3d.ZERO));
                }
            }
        }
    }

    // Ticks to the next throw, -1 with no hands (debug overlay).
    static int throwLeft(Hands hands) {
        return hands.hands.isEmpty() ? -1 : hands.next;
    }

    // A hand was broken at this angle round the arena: its arm crumbles, the hand itself shoots up to the nearest free slot out there.
    static void spawn(ServerWorld world, PupilArena arena, Hands hands, PupilIceHand.Rig rig, double angle) {
        for (int tries = 0; tries < 40 && taken(hands, angle); tries++) {
            angle += APART / 2;
        }
        Hand hand = new Hand(rig.detach(world), angle);
        hands.hands.add(hand);
        Vec3d out = out(angle + hands.way * SPEED * RISE), palm = palm(arena, out, RISE, 0);
        upright(world, hand, out, palm, RISE);
        CoppercaDisplays.playSound(world, palm, "minecraft:entity.illusioner.mirror_move", 4F, 0.5F);
        CoppercaDisplays.playSound(world, palm, "minecraft:item.trident.riptide_3", 4F, 0.6F);
    }

    private static boolean taken(Hands hands, double angle) {
        return hands.hands.stream().anyMatch(hand -> Math.abs(MathHelper.wrapDegrees(Math.toDegrees(hand.angle - angle))) < Math.toDegrees(APART));
    }

    // Every tick of phase 5.
    static void tick(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, Hands hands) {
        List<Hand> idle = hands.hands.stream().filter(Hand::idle).toList();
        if (!hands.hands.isEmpty() && --hands.next <= 0 && !idle.isEmpty()) {
            idle.get(world.getRandom().nextInt(idle.size())).throwAge = 0;
            hands.next = Math.max(THROW_MIN, THROW_EVERY - THROW_LESS * hands.hands.size());
        } else if (IllusionerVindicators.due(world, fight) && !idle.isEmpty()) { // none without a floating hand to bring them
            idle.get(world.getRandom().nextInt(idle.size())).slamAge = 0;
            fight.vindicatorsIn = IllusionerVindicators.EVERY;
        }
        for (Hand hand : hands.hands) {
            tick(world, boss, fight, hands, hand);
        }
    }

    private static void tick(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, Hands hands, Hand hand) {
        assert (hand.throwAge >= 0 ? 1 : 0) + (hand.slamAge >= 0 ? 1 : 0) + (hand.poundAge >= 0 ? 1 : 0) <= 1 : "a floating hand doing two attacks at once";
        int age = hand.age++;
        hand.angle += hands.way * SPEED; // its slot drifts on whatever it does, so it never meets another
        if (age < RISE) { // still gliding up from its arm
            return;
        }
        PupilArena arena = fight.arena;
        Vec3d out = out(hand.angle);
        if (hand.poundIn > 0) {
            hand.poundIn--;
        } else if (hand.idle()) {
            startPound(world, fight, hand);
        }
        if (hand.poundAge >= 0) {
            pound(world, fight, hand, out);
            return;
        }
        if (hand.slamAge >= 0) {
            slam(world, fight, hand, out);
            return;
        }
        int t = hand.throwAge;
        if (t >= 0) {
            hand.throwAge = t + 1 > DONE ? -1 : t + 1;
        }
        Vec3d palm = palm(arena, out, age, lunge(t)), held = palm.subtract(out.multiply(IllusionerThrow.SIZE / 2 + 0.4)); // the block sits against the palm
        int step = t >= WOUND ? 1 : STEP;
        if (age % step == 0) {
            upright(world, hand, out, palm, step);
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

    // It makes a fist, flies over the arena's middle, slams the vindicators down there and goes back to its slot.
    private static void slam(ServerWorld world, IllusionerBoss.Fight fight, Hand hand, Vec3d out) {
        int s = hand.slamAge++;
        PupilArena arena = fight.arena;
        Vec3d middle = arena.surface(arena.centre.x, arena.centre.z);
        Vec3d slot = palm(arena, out, hand.age, 0), high = middle.add(0, APEX, 0), low = middle.add(0, 0.35, 0);
        Vec3d up = UP.subtract(out.multiply(0.2)).normalize(), down = out.negate(); // fingers: upright in its slot, level (palm down) over the middle
        if (s == 0) {
            pose(world, hand, up, side(out), FIST, slot, CLENCH);
            CoppercaDisplays.playSound(world, middle, "minecraft:entity.vindicator.celebrate", 4F, 0.7F);
            CoppercaDisplays.playSound(world, middle, "minecraft:entity.evoker.prepare_attack", 4F, 0.8F);
        } else if (s >= CLENCH && s < OVER) { // swoops in over the arena, turning palm down
            if ((s - CLENCH) % 2 == 0) {
                double u = CoppercaDisplays.smooth((s - CLENCH + 2) / (double) REACH);
                pose(world, hand, up.lerp(down, u).normalize(), side(out), FIST, slot.lerp(high, u).add(0, Math.sin(u * Math.PI) * ARC, 0), 2);
            }
        } else if (s == OVER) { // rears up, squeezing
            pose(world, hand, down.add(0, 0.35, 0).normalize(), side(out), CLENCHED, high.add(0, REAR, 0), HANG);
            CoppercaDisplays.playSound(world, high, "minecraft:block.amethyst_block.break", 4F, 0.6F);
        } else if (s >= OVER + HANG && s < DROPPED) { // and comes down hard
            double t = (s - OVER - HANG + 1) / (double) DROP;
            pose(world, hand, down, side(out), CLENCHED, high.add(0, REAR, 0).lerp(low, t * t), 1);
            if (s == OVER + HANG) {
                CoppercaDisplays.playSound(world, middle, "minecraft:entity.illusioner.cast_spell", 4F, 0.6F);
            }
        } else if (s == DROPPED) { // springs open: out they come
            pose(world, hand, down, side(out), SPRUNG, low.add(0, 1.5, 0), 4);
            IllusionerVindicators.release(world, fight, middle);
            CoppercaGuards.shake(world, middle, 12, 0.8F);
        } else if (s >= LEAVE && s < HOME) { // arcs back to its slot (which has drifted on), turning upright
            if ((s - LEAVE) % 2 == 0) {
                double u = CoppercaDisplays.smooth((s - LEAVE + 2) / (double) RETURN);
                pose(world, hand, down.lerp(up, u).normalize(), side(out), SPRUNG + (OPEN - SPRUNG) * u, low.add(0, 1.5, 0).lerp(slot, u).add(0, Math.sin(u * Math.PI) * ARC, 0), 2);
            }
        } else if (s >= HOME) {
            hand.slamAge = -1;
        }
        if (s < DROPPED && s % 4 == 0) {
            IllusionerVindicators.ring(world, middle);
        }
    }

    // Every 18s: a random player of the fight is its mark, the floor round them turns to snow.
    private static void startPound(ServerWorld world, IllusionerBoss.Fight fight, Hand hand) {
        hand.poundIn = POUND_EVERY;
        List<ServerPlayerEntity> players = IllusionerBoss.fighters(world, fight);
        if (players.isEmpty()) {
            return;
        }
        ServerPlayerEntity player = players.get(world.getRandom().nextInt(players.size()));
        Vec3d floor = IllusionerBoss.inside(fight.arena, player.getPos(), 2);
        hand.spot = new Vec3d(Math.floor(floor.x) + 0.5, floor.y, Math.floor(floor.z) + 0.5);
        hand.poundAge = 0;
        PupilArena arena = fight.arena;
        BlockPos middle = BlockPos.ofFloored(hand.spot.x, arena.floorY, hand.spot.z);
        int r = (int) Math.ceil(POUND_RADIUS);
        for (BlockPos pos : BlockPos.iterate(middle.add(-r, 0, -r), middle.add(r, 0, r))) {
            BlockState state = world.getBlockState(pos);
            if (Math.hypot(pos.getX() + 0.5 - hand.spot.x, pos.getZ() + 0.5 - hand.spot.z) <= POUND_RADIUS && PupilArena.isIce(state) && !state.isOf(SNOW.getBlock())) {
                hand.snowed.put(pos.toImmutable(), state);
                world.setBlockState(pos, SNOW, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
        }
        CoppercaDisplays.playSound(world, hand.spot, "minecraft:block.powder_snow.place", 3F, 0.5F);
        CoppercaDisplays.playSound(world, hand.spot, "minecraft:entity.evoker.prepare_attack", 3F, 0.6F);
    }

    // The slam on a player: flies over the snow, winds up trembling, slams flat into it 3s after the snow showed, rests, goes back.
    private static void pound(ServerWorld world, IllusionerBoss.Fight fight, Hand hand, Vec3d out) {
        int p = hand.poundAge++;
        PupilArena arena = fight.arena;
        Vec3d slot = palm(arena, out, hand.age, 0), spot = hand.spot;
        Vec3d in = new Vec3d(slot.x - spot.x, 0, slot.z - spot.z); // from the spot towards its slot: the hand comes in from there
        in = in.lengthSquared() < 0.01 ? out : in.normalize();
        Vec3d high = spot.add(in.multiply(POUND_BACKSET)).add(0, POUND_HIGH, 0), low = spot.add(0, 0.35, 0), slotUp = UP.subtract(out.multiply(0.2)).normalize();
        if (p < POUND_FLY) { // flies over, fingers turning up
            if (p % 2 == 0) {
                double u = CoppercaDisplays.smooth((p + 2) / (double) POUND_FLY);
                pose(world, hand, slotUp.lerp(UP, u).normalize(), side(in), OPEN + (0.1 - OPEN) * u, slot.lerp(high, u).add(0, Math.sin(u * Math.PI) * ARC, 0), 2);
            }
        } else if (p < POUND_UP) { // trembling over the snow
            if (p % 2 == 0) {
                pose(world, hand, UP, side(in), 0.1, high.add(Math.sin(p * 0.7) * 0.35, Math.sin(p * 1.1 + 1) * 0.17, Math.cos(p * 0.9) * 0.35), 2);
            }
            if (p % 8 == 0) {
                CoppercaDisplays.playSound(world, spot, "minecraft:block.note_block.basedrum", 2F, 0.5F + p * 0.02F);
            }
            for (int i = 0; i < 6; i++) {
                double angle = world.getRandom().nextDouble() * Math.PI * 2, distance = Math.sqrt(world.getRandom().nextDouble()) * POUND_RADIUS;
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, spot.x + Math.cos(angle) * distance, spot.y + 0.2, spot.z + Math.sin(angle) * distance, 1, 0.1, 0.4, 0.1, 0.02);
            }
        } else if (p < POUND_WARN) { // and slams flat into it, eased in
            double t = (p - POUND_UP + 1) / (double) POUND_DROP;
            pose(world, hand, UP.lerp(in.negate(), t).normalize(), side(in), 0.1 + (0.05 - 0.1) * t, high.lerp(low, t * t), 1);
            if (p == POUND_UP) {
                CoppercaDisplays.playSound(world, high, "minecraft:entity.illusioner.cast_spell", 3F, 0.5F);
            }
        } else if (p == POUND_WARN) {
            smash(world, fight, hand, in);
        } else if (p == POUND_LIFT) {
            unsnow(world, hand);
        } else if (p > POUND_LIFT && p < POUND_DONE) { // back to its slot (drifted on meanwhile), turning upright
            if ((p - POUND_LIFT) % 2 == 1) {
                double u = CoppercaDisplays.smooth((p - POUND_LIFT + 1) / (double) POUND_BACK);
                pose(world, hand, in.negate().lerp(slotUp, u).normalize(), side(in), 0.05 + (OPEN - 0.05) * u, low.lerp(slot, u).add(0, Math.sin(u * Math.PI) * ARC, 0), 2);
            }
        } else if (p >= POUND_DONE) {
            hand.poundAge = -1;
            hand.spot = null;
        }
    }

    // It lands: everyone on the snow (or near the hand) is hit and thrown, the floor pops round it.
    private static void smash(ServerWorld world, IllusionerBoss.Fight fight, Hand hand, Vec3d in) {
        PupilArena arena = fight.arena;
        Vec3d at = hand.spot;
        RaverphalasRoar.popAround(world, BlockPos.ofFloored(at.x, arena.floorY, at.z), (int) POUND_RADIUS + 1);
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, BITS), at.x, at.y + 0.3, at.z, 100, 3, 0.4, 3, 0.4);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 0.3, at.z, 70, 4, 0.4, 4, 0.25);
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 5, 2.5, 0.3, 2.5, 0);
        CoppercaDisplays.playSound(world, at, "minecraft:item.mace.smash_ground_heavy", 5F, 0.5F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.generic.explode", 3F, 0.6F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 4F, 0.4F);
        CoppercaGuards.shake(world, at, 14, 0.8F);
        for (ServerPlayerEntity player : IllusionerBoss.fighters(world, fight)) {
            double dx = player.getX() - at.x, dz = player.getZ() - at.z;
            if (Math.hypot(dx, dz) <= POUND_RADIUS + 0.5 && player.getY() < arena.floorY + 4 || player.getPos().distanceTo(at) < 4) {
                player.damage(world, IllusionerBoss.frost(world, "ice_hand"), POUND_DAMAGE);
                Vec3d away = Math.hypot(dx, dz) < 0.1 ? in.negate() : new Vec3d(dx, 0, dz).normalize();
                player.addVelocity(away.x * 0.4, 0.9, away.z * 0.4);
                player.velocityModified = true;
            }
        }
    }

    private static void unsnow(ServerWorld world, Hand hand) {
        hand.snowed.forEach((pos, state) -> {
            if (world.getBlockState(pos).isOf(SNOW.getBlock())) {
                world.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
        });
        hand.snowed.clear();
    }

    private static Vec3d out(double angle) {
        return new Vec3d(Math.cos(angle), 0, Math.sin(angle));
    }

    private static Vec3d side(Vec3d out) {
        return new Vec3d(-out.z, 0, out.x);
    }

    // Where the palm's middle is at this age: in its slot outside the rim, bobbing, 'lunge' blocks towards the arena's middle.
    private static Vec3d palm(PupilArena arena, Vec3d out, int age, double lunge) {
        return arena.surface(arena.centre.x, arena.centre.z).add(out.multiply(arena.radius + OUTSIDE - lunge)).add(0, HEIGHT + Math.sin(age * 0.05) * BOB, 0);
    }

    // Blocks towards the middle at throw age t: drawn back, flung forward, then back to its slot.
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

    // Fingers up, palm to the middle.
    private static void upright(ServerWorld world, Hand hand, Vec3d out, Vec3d palm, int duration) {
        pose(world, hand, UP.subtract(out.multiply(0.2)).normalize(), side(out), hand.block != null ? HOLDING : OPEN, palm, duration);
    }

    // The hand turned and curled like this, gliding to the spot over 'duration' ticks.
    private static void pose(ServerWorld world, Hand hand, Vec3d fingers, Vec3d thumb, double curl, Vec3d palm, int duration) {
        hand.rig.turn(fingers, thumb);
        hand.rig.curl(world, curl, duration);
        hand.rig.move(world, hand.rig.holding(palm), duration);
    }

    static void clear(ServerWorld world, Hands hands) {
        for (Hand hand : hands.hands) {
            if (hand.rig != null) {
                hand.rig.discard(world);
            }
            CoppercaDisplays.discard(world, hand.block);
            unsnow(world, hand);
        }
        hands.hands.clear();
    }
}
