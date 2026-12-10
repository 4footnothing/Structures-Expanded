package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.block.ArenaIceBlock;
import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceHand;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceRain;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// Phases 4-5: ten blue ice cubes on the arena's rim, a giant frozen arm (PupilIceHand.Rig, 1.87x the Pupil's hand) out of each.
// The arena floor is cut into ten slices by blue lines, one per arm (IllusionerBoss.floor). Phase 4's change: the cubes appear one by one
// high above the rim and slam down onto it, then the arms burst out together (nothing attacks meanwhile).
// Phase 4: every 5s two arms slam: their slice of the floor turns to snow while the hand winds up in the sky, trembling; then it slams
// flat into the slice (everyone standing on the snow is hit and thrown, the floor pops round the hand) and the snow turns back to ice.
// 2.5s after each slam three others reach up into the sky, palms to the middle, and shake while ice cubes fly up out of them: hail
// falls on the arena (PupilIceRain, a warning line under each block). Phase 5: the Illusioner and nine copies (IllusionerClones) stand
// under the arms; its own arm's hand comes down round it, cupping it on its little finger's edge. Three hits crack and shatter that hand (and its arm and cube),
// then one melee hit on the Illusioner counts and it moves to another arm; after 15s it moves anyway. Each hit takes its health over the
// hands left, so the last hand's hit kills it. The guard hand can't be walked through (IllusionerHandWall); each broken hand
// lets out a stray-summoning evoker (IllusionerMinions) and shoots up off its crumbling arm to float round the arena, throwing giant
// ice blocks and slamming vindicators into the middle (IllusionerFloatingHands). Two arms stay up in the sky calling hail all the time; others still slam.
// Every move is stepped every 1-2 ticks with the hand gliding as long as the arm's stretch, so hand, fingers and arm stay joined.
// Saved in its fight: each arm's state and pose, cubes, rigs, copies and floating hands made again on load (restore).
final class IllusionerArms {

    static final int COUNT = 10;
    static final float SCALE = 1.87F;
    private static final float CUBE = 3F;
    private static final double CUBE_IN = 2, STAND_IN = 7.5, SLICE_INNER = 11, CUBE_DROP = 16;
    private static final int SLAM_EVERY = 100, SUMMON_OFFSET = 50, SLAMMERS = 2, SUMMONERS = 3, SKY_HOLDERS = 2;
    private static final int WINDUP = 14, WARN = 32, SLAM = 4, HOLD = 16, BACK = 20, RAISE = 16, SHAKE = 32;
    private static final int HAIL_SPOTS = 34, HAIL_EVERY = 30, HAIL_SPOTS_FIVE = 12, GUARD_TICKS = 300, SHIELD_HITS = 3;
    private static final double CUP_BACK = 3.2, CUP_SIDE = 1.1, CUP_HEIGHT = 2.9, CUP_CURL = 1, HITBOX = 9, HITBOX_HEIGHT = 7;
    // Moving to another hand: clients glide any jump under 64 blocks over 3 ticks (and an invisible illusioner is still drawn, as its
    // mirror copies), so it drops HIDE under the floor first, then HOP ticks later (its new spot has reached clients by then) on to the new
    // hand: both jumps are over 64 blocks, so clients snap it. Its name tag shows again REAPPEAR ticks after it left.
    private static final int REAPPEAR = 10, HOP = 4;
    private static final double HIDE = 70;
    private static final float SLAM_DAMAGE = 10;
    private static final int POP_RADIUS = 7;
    private static final String HITBOX_TAG = "illusioner_hand";
    private static final BlockState CUBE_STATE = Blocks.BLUE_ICE.getDefaultState(), BITS_STATE = Blocks.PACKED_ICE.getDefaultState(),
            SNOW = ArenaIceBlock.of(Blocks.SNOW_BLOCK.getDefaultState()), CRACKED = Blocks.ICE.getDefaultState(), SHATTERED = Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState();
    private static final Vec3d UP = new Vec3d(0, 1, 0);

    private enum Action { NONE, SLAM, SUMMON, SKY, GUARD }

    // Where the palm's middle is, which way the fingers point, how curled they are, which way the thumb's side of the hand faces.
    private record Pose(Vec3d palm, Vec3d fingers, double curl, Vec3d thumb) {
        static final Codec<Pose> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("palm").forGetter(Pose::palm),
                Vec3d.CODEC.fieldOf("fingers").forGetter(Pose::fingers),
                Codec.DOUBLE.fieldOf("curl").forGetter(Pose::curl),
                Vec3d.CODEC.fieldOf("thumb").forGetter(Pose::thumb)
        ).apply(instance, Pose::new));

        Pose lerp(Pose to, double t) {
            return new Pose(palm.lerp(to.palm, t), fingers.lerp(to.fingers, t).normalize(), curl + (to.curl - curl) * t, thumb.lerp(to.thumb, t).normalize());
        }

        // A smooth tremble round the pose (the palm sways, the fingers keep their shape).
        Pose sway(int t, double amount) {
            return new Pose(palm.add(Math.sin(t * 0.7) * amount, Math.sin(t * 1.1 + 1) * amount * 0.5, Math.cos(t * 0.9) * amount), fingers, curl, thumb);
        }
    }

    static final class Arm {
        // An arm as saved; made again on its arena (restore). timers: t, moveAge, moveLength, step, hits.
        record Saved(int index, Optional<PupilIceHand.Rig.State> rig, boolean alive, boolean cube, String action, int[] timers, boolean easeIn,
                     Optional<Pose> pose, Optional<Pose> from, Optional<Pose> to, List<BlockPos> snowed, List<BlockState> under) {
            static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.INT.fieldOf("index").forGetter(Saved::index),
                    PupilIceHand.Rig.State.CODEC.optionalFieldOf("rig").forGetter(Saved::rig),
                    Codec.BOOL.fieldOf("alive").forGetter(Saved::alive),
                    Codec.BOOL.fieldOf("cube").forGetter(Saved::cube),
                    Codec.STRING.fieldOf("action").forGetter(Saved::action),
                    Codec.INT_STREAM.xmap(stream -> stream.toArray(), Arrays::stream).fieldOf("timers").forGetter(Saved::timers),
                    Codec.BOOL.fieldOf("ease_in").forGetter(Saved::easeIn),
                    Pose.CODEC.optionalFieldOf("pose").forGetter(Saved::pose),
                    Pose.CODEC.optionalFieldOf("from").forGetter(Saved::from),
                    Pose.CODEC.optionalFieldOf("to").forGetter(Saved::to),
                    BlockPos.CODEC.listOf().fieldOf("snowed").forGetter(Saved::snowed),
                    BlockState.CODEC.listOf().fieldOf("under").forGetter(Saved::under)
            ).apply(instance, Saved::new));
        }

        final int index;
        final double angle;
        final Vec3d out;    // level, outwards from the middle
        final Vec3d cube;   // the cube's centre
        final Vec3d root;   // where the arm leaves the cube
        final Vec3d stand;  // phase 5: where an Illusioner stands under it
        final Vec3d slam;   // the floor spot its hand slams on, in its slice
        UUID cubeId;
        PupilIceHand.Rig rig;
        boolean alive = true;
        Action action = Action.NONE;
        int t;
        Pose pose, from, to;
        int moveAge, moveLength, step, hits;
        boolean easeIn;
        final Map<BlockPos, BlockState> snowed = new HashMap<>();

        Arm(PupilArena arena, int index) {
            this.index = index;
            this.angle = index * 2 * Math.PI / COUNT + Math.PI / COUNT;
            this.out = new Vec3d(Math.cos(angle), 0, Math.sin(angle));
            Vec3d floor = arena.surface(arena.centre.x, arena.centre.z);
            this.cube = floor.add(out.multiply(arena.radius - CUBE_IN)).add(0, CUBE / 2, 0);
            this.root = cube.add(0, CUBE / 2 - 0.3, 0);
            this.stand = floor.add(out.multiply(arena.radius - STAND_IN));
            this.slam = floor.add(out.multiply(arena.radius * 0.5)).add(0, 0.35, 0);
        }

        Pose rest() {
            return poseAt(root.subtract(out.multiply(4)).add(0, 10, 0), UP.multiply(0.5).subtract(out).normalize(), 0.45);
        }

        Pose windup() {
            return poseAt(root.subtract(out.multiply(3)).add(0, 15, 0), UP, 0.1);
        }

        Pose slammed() {
            return poseAt(slam, out.negate(), 0.05);
        }

        Pose sky() {
            return poseAt(root.subtract(out.multiply(6)).add(0, 24, 0), UP.subtract(out.multiply(0.35)).normalize(), 0);
        }

        // A pose with the hand turned round its arm's hinge as usual.
        Pose poseAt(Vec3d palm, Vec3d fingers, double curl) {
            return new Pose(palm, fingers, curl, new Vec3d(-out.z, 0, out.x));
        }

        // Cupping it: the hand stands on its little finger's edge behind it (palm to the middle, thumb on top), the fingers curling round its
        // side and in front of it, the thumb arching over. Solid: IllusionerHandWall.
        Pose guard() {
            Vec3d along = out.negate().crossProduct(UP); // the fingers' way (the palm then faces the middle)
            return new Pose(stand.add(out.multiply(CUP_BACK)).subtract(along.multiply(CUP_SIDE)).add(0, CUP_HEIGHT, 0), along, CUP_CURL, UP);
        }

        // Inside the cupped hand (where hits show).
        Vec3d front() {
            return stand.add(0, 2.5, 0);
        }

        Saved save() {
            return new Saved(index, Optional.ofNullable(rig).map(PupilIceHand.Rig::state), alive, alive && cubeId != null, action.name(),
                    new int[] {t, moveAge, moveLength, step, hits}, easeIn, Optional.ofNullable(pose), Optional.ofNullable(from), Optional.ofNullable(to),
                    List.copyOf(snowed.keySet()), List.copyOf(snowed.values()));
        }
    }

    // A small ice cube flying up out of a summoning hand into the sky.
    private record Rising(UUID id, int[] age) {
    }

    static final class Arms {
        static final Codec<Arms> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Arm.Saved.CODEC.listOf().fieldOf("arms").forGetter(a -> a.saved != null ? a.saved : a.arms.stream().map(Arm::save).toList()),
                IllusionerFloatingHands.Hands.CODEC.fieldOf("floating").forGetter(a -> a.floating),
                IllusionerClones.Clones.CODEC.optionalFieldOf("clones").forGetter(a -> Optional.ofNullable(a.clones)),
                BlockPos.CODEC.listOf().fieldOf("wall").forGetter(a -> a.wall),
                Codec.INT_STREAM.xmap(stream -> stream.toArray(), Arrays::stream).fieldOf("timers").forGetter(a -> new int[] {a.age, a.guard, a.moveAt, a.reappear}),
                Codec.BOOL.fieldOf("exposed").forGetter(a -> a.exposed),
                Uuids.INT_STREAM_CODEC.optionalFieldOf("hitbox").forGetter(a -> Optional.ofNullable(a.hitbox)),
                ItemStack.OPTIONAL_CODEC.fieldOf("bow").forGetter(a -> a.bow),
                Codec.BOOL.optionalFieldOf("loose", false).forGetter(a -> a.loose)
        ).apply(instance, (saved, floating, clones, wall, timers, exposed, hitbox, bow, loose) -> {
            Arms arms = new Arms(floating);
            arms.saved = saved;
            arms.clones = clones.orElse(null);
            arms.wall.addAll(wall);
            if (timers.length == 4) {
                arms.age = timers[0];
                arms.guard = timers[1];
                arms.moveAt = timers[2];
                arms.reappear = timers[3];
            }
            arms.exposed = exposed;
            arms.hitbox = hitbox.orElse(null);
            arms.bow = bow;
            arms.loose = loose;
            return arms;
        }));

        final List<Arm> arms = new ArrayList<>();
        List<Arm.Saved> saved; // read from a save: the arms to make again (restore)
        final List<Rising> rising = new ArrayList<>();
        final IllusionerFloatingHands.Hands floating; // phase 5: the broken hands, back without arms
        IllusionerClones.Clones clones;
        final List<BlockPos> wall = new ArrayList<>(); // the guard hand's barrier blocks (IllusionerHandWall)
        int age, guard = -1, moveAt;
        boolean exposed;
        UUID hitbox;
        int reappear;                    // ticks until it shows again after moving to another hand
        ItemStack bow = ItemStack.EMPTY; // what it held meanwhile (invisible mobs still show it)
        boolean loose;                   // its last hand is broken: it fights loose among copies (IllusionerLastStand)
        final List<IllusionerLastStand.Runner> runners = new ArrayList<>(); // not saved: made again
        boolean runnersUp;
        Vec3d goal; // where it runs to next in its last stand

        Arms(IllusionerFloatingHands.Hands floating) {
            this.floating = floating;
        }
    }

    static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (entity instanceof InteractionEntity box && box.getCommandTags().contains(HITBOX_TAG) && world instanceof ServerWorld server) {
                for (IllusionerBoss.Fight fight : IllusionerBoss.fights()) {
                    if (fight.world == server && fight.arms != null && box.getUuid().equals(fight.arms.hitbox)) {
                        hitShield(server, fight);
                    }
                }
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });
    }

    static Arms create() {
        return new Arms(new IllusionerFloatingHands.Hands());
    }

    // Read from a save: arms, cubes, rigs (cracks too), floating hands and copies again, as they were.
    static void restore(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        if (arms.saved == null) {
            return;
        }
        for (Arm.Saved saved : arms.saved) {
            Arm arm = new Arm(fight.arena, saved.index());
            arm.alive = saved.alive();
            arm.action = Action.valueOf(saved.action());
            int[] timers = saved.timers();
            if (timers.length == 5) {
                arm.t = timers[0];
                arm.moveAge = timers[1];
                arm.moveLength = timers[2];
                arm.step = timers[3];
                arm.hits = timers[4];
            }
            arm.easeIn = saved.easeIn();
            arm.pose = saved.pose().orElse(null);
            arm.from = saved.from().orElse(null);
            arm.to = saved.to().orElse(null);
            for (int i = 0; i < Math.min(saved.snowed().size(), saved.under().size()); i++) {
                arm.snowed.put(saved.snowed().get(i), saved.under().get(i));
            }
            if (saved.cube()) { // still high up if it hadn't slammed down yet
                boolean high = fight.phase == IllusionerBoss.Phase.FOUR_IN && fight.phaseAge < CUBE_FIRST + arm.index * CUBE_GAP + 10;
                arm.cubeId = CoppercaDisplays.summonBlock(world, high ? arm.cube.add(0, CUBE_DROP, 0) : arm.cube, CUBE_STATE, IllusionerBoss.FX_TAG,
                        BossProjectiles.spinTransform(CUBE, (float) Math.PI * 2, true), 1);
            }
            saved.rig().ifPresent(state -> {
                arm.rig = PupilIceHand.Rig.of(world, state, IllusionerBoss.FX_TAG);
                for (int hit = 1; hit <= Math.min(arm.hits, SHIELD_HITS - 1); hit++) {
                    arm.rig.recolor(world, hit == 1 ? CRACKED : SHATTERED, hit == 1 ? 3 : 2, hit - 1);
                }
            });
            arms.arms.add(arm);
        }
        arms.saved = null;
        IllusionerFloatingHands.restore(world, arms.floating);
        if (arms.clones != null) {
            IllusionerClones.restore(world, boss, fight);
        }
    }

    static boolean exposed(Arms arms) {
        return arms != null && arms.exposed;
    }

    static boolean loose(Arms arms) {
        return arms != null && arms.loose;
    }

    // Phase 5: hands broken so far (its music grows with them).
    static int broken(Arms arms) {
        return arms == null ? 0 : (int) arms.arms.stream().filter(arm -> !arm.alive).count();
    }

    // Phase 5: the share of its health one hit takes (the hands left, counting the one just broken).
    static float hitShare(Arms arms) {
        return 1F / (1 + (int) arms.arms.stream().filter(arm -> arm.alive).count());
    }

    // Phase 4's change, by its age: a cube appears high over each arm's spot one by one and slams down onto the rim, then the arms burst out.
    static final int RISE_TICKS = 150;
    static final int ARMS_AT = 112;
    private static final int CUBE_FIRST = 10, CUBE_GAP = 8, CUBE_FALL = 6;

    static void rise(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, int age) {
        Arms arms = fight.arms;
        PupilArena arena = fight.arena;
        if (arms.arms.isEmpty()) {
            for (int i = 0; i < COUNT; i++) {
                arms.arms.add(new Arm(arena, i));
            }
        }
        for (Arm arm : arms.arms) {
            int appear = CUBE_FIRST + arm.index * CUBE_GAP;
            Vec3d high = arm.cube.add(0, CUBE_DROP, 0);
            if (age >= appear - 10 && age < appear) { // ice gathers where it will appear
                IllusionerGiantCubes.gather(world, high, (age - appear + 10) / 10.0);
            }
            if (age == appear) {
                arm.cubeId = CoppercaDisplays.summonBlock(world, high, CUBE_STATE, IllusionerBoss.FX_TAG, BossProjectiles.spinTransform(0.1F, 0, true), 1);
                CoppercaDisplays.animate(world, arm.cubeId, BossProjectiles.spinTransform(CUBE, (float) Math.PI * 2, true), 8);
                IllusionerGiantCubes.flash(world, high);
            }
            if (age == appear + 10 && world.getEntity(arm.cubeId) instanceof DisplayEntity display) { // slams down onto the rim
                display.setTeleportDuration(CUBE_FALL);
                CoppercaDisplays.move(world, arm.cubeId, arm.cube);
                CoppercaDisplays.playSound(world, high, "minecraft:entity.firework_rocket.launch", 2F, 0.5F);
            }
            if (age == appear + 10 + CUBE_FALL) {
                RaverphalasRoar.popAround(world, BlockPos.ofFloored(arm.cube.x, arena.floorY, arm.cube.z), 4);
                CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, CUBE_STATE), arm.cube.x, arm.cube.y - 1.4, arm.cube.z, 50, 1.6, 0.2, 1.6, 0.3);
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, arm.cube.x, arm.cube.y - 1.4, arm.cube.z, 30, 2, 0.2, 2, 0.15);
                CoppercaDisplays.playSound(world, arm.cube, "minecraft:item.mace.smash_ground_heavy", 3F, 0.6F);
                CoppercaDisplays.playSound(world, arm.cube, "minecraft:block.glass.break", 2F, 0.5F);
                CoppercaGuards.shake(world, arm.cube, 6, 0.4F);
            }
        }
        if (age == ARMS_AT) { // the arms burst out of every cube at once
            for (Arm arm : arms.arms) {
                arm.rig = new PupilIceHand.Rig(world, arm.root, arm.out, SCALE, IllusionerBoss.FX_TAG).smooth();
                arm.pose = arm.poseAt(arm.root.add(0, 1, 0), UP, -0.45);
                apply(world, arm, arm.pose, 1);
                go(arm, arm.rest(), 14, 2, false);
                CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, BITS_STATE), arm.root.x, arm.root.y, arm.root.z, 60, 1.2, 0.8, 1.2, 0.4);
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, arm.root.x, arm.root.y + 1, arm.root.z, 30, 1, 1.5, 1, 0.2);
            }
            CoppercaDisplays.playSound(world, arena.centre, "minecraft:entity.evoker.prepare_attack", 5F, 0.5F);
            CoppercaDisplays.playSound(world, arena.centre, "minecraft:block.amethyst_block.break", 5F, 0.5F);
            CoppercaDisplays.playSound(world, arena.centre, "minecraft:entity.generic.explode", 4F, 0.6F);
            CoppercaGuards.shake(world, arena.centre, 14, 0.6F);
        }
        tickArms(world, boss, fight);
    }

    // Phase 4 skipped (bossphase straight to 5): every cube on the rim and every arm out at rest, with none of the rise.
    static void instant(ServerWorld world, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        for (int i = 0; i < COUNT; i++) {
            Arm arm = new Arm(fight.arena, i);
            arm.cubeId = CoppercaDisplays.summonBlock(world, arm.cube, CUBE_STATE, IllusionerBoss.FX_TAG, BossProjectiles.spinTransform(CUBE, (float) Math.PI * 2, true), 1);
            arm.rig = new PupilIceHand.Rig(world, arm.root, arm.out, SCALE, IllusionerBoss.FX_TAG).smooth();
            apply(world, arm, arm.rest(), 1);
            arms.arms.add(arm);
        }
    }

    // Phase 4: slams and hail on their timers.
    static void tickFour(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        arms.age++;
        if (arms.age % SLAM_EVERY == 20) {
            slams(world, fight, SLAMMERS);
        }
        if (arms.age % SLAM_EVERY == 20 + SUMMON_OFFSET) {
            summon(world, boss, fight, SUMMONERS, HAIL_SPOTS);
        }
        tickArms(world, boss, fight);
    }

    // Phase 5's change: the Illusioner and its copies take their places under the arms; one hand guards it.
    static void split(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        arms.clones = new IllusionerClones.Clones();
        arms.arms.forEach(arm -> {
            unsnow(world, arm);
            start(world, arm, Action.NONE);
        });
        guard(world, boss, fight, world.getRandom().nextInt(COUNT), false);
    }

    static int moveLeft(IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        return arms == null || arms.guard < 0 ? -1 : Math.max(0, arms.moveAt - arms.age);
    }

    // Phase 5: the guard hand and its 15s, hands in the sky calling hail, others slamming.
    static void tickFive(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        arms.age++;
        if (arms.loose) {
            IllusionerLastStand.tick(world, boss, fight);
        } else {
            holdGuard(world, boss, fight);
        }
        long inSky = arms.arms.stream().filter(arm -> arm.alive && arm.action == Action.SKY).count();
        if (inSky < SKY_HOLDERS) {
            List<Arm> idle = idle(arms);
            if (!idle.isEmpty()) {
                start(world, idle.get(world.getRandom().nextInt(idle.size())), Action.SKY);
            }
        }
        if (arms.age % 100 == 50) {
            slams(world, fight, 1);
        }
        if (arms.age % HAIL_EVERY == 0) {
            hail(world, boss, fight, HAIL_SPOTS_FIVE);
        }
        IllusionerFloatingHands.tick(world, boss, fight, arms.floating); // they throw the giant ice blocks
        IllusionerClones.tick(world, boss, fight);
        tickArms(world, boss, fight);
    }

    // It stands under its guard hand (moving to another every 15s), hidden for a moment as it moves.
    private static void holdGuard(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        if (arms.reappear > 0) {
            arms.reappear--;
            if (arms.reappear == REAPPEAR - HOP && arms.guard >= 0) { // out of sight under the floor: on to its new hand
                Arm to = arms.arms.get(arms.guard);
                boss.refreshPositionAndAngles(to.stand.x, to.stand.y, to.stand.z, yawToMiddle(to), 0);
                IllusionerClones.poof(world, to.stand);
            }
            if (arms.reappear == 0) { // there: its name shows again
                boss.setCustomNameVisible(true);
                if (boss.isInvisible()) { // a fight saved by an older version, mid-move (it hid by invisibility then)
                    boss.setInvisible(false);
                    boss.equipStack(EquipmentSlot.MAINHAND, arms.bow);
                }
            }
        }
        Arm guard = arms.guard >= 0 ? arms.arms.get(arms.guard) : null;
        if (guard != null && arms.reappear <= REAPPEAR - HOP && boss.getPos().squaredDistanceTo(guard.stand) > 0.1) { // it holds its spot
            boss.refreshPositionAndAngles(guard.stand.x, guard.stand.y, guard.stand.z, boss.getYaw(), boss.getPitch());
        }
        boss.setVelocity(Vec3d.ZERO); // a hit's knockback can't slide it off
        if (arms.exposed && arms.age % 4 == 0) { // a ring of frost round it while it can be hit
            for (int i = 0; i < 12; i++) {
                double angle = i * Math.PI / 6 + arms.age * 0.1;
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, boss.getX() + Math.cos(angle) * 1.2, boss.getY() + 1, boss.getZ() + Math.sin(angle) * 1.2);
            }
        }
        if (arms.age >= arms.moveAt) {
            move(world, boss, fight);
        }
    }

    // The guard hand was hit: it cracks, and the third hit shatters it.
    private static void hitShield(ServerWorld world, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        if (arms.guard < 0 || arms.exposed || fight.phase != IllusionerBoss.Phase.FIVE) {
            return;
        }
        Arm arm = arms.arms.get(arms.guard);
        Vec3d at = arm.front();
        int hits = ++arm.hits;
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, BITS_STATE), at.x, at.y, at.z, 40, 1.5, 2, 1.5, 0.25);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.hit", 3F, 0.5F + hits * 0.15F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.amethyst_block.hit", 3F, 0.6F);
        if (hits < SHIELD_HITS) {
            arm.rig.recolor(world, hits == 1 ? CRACKED : SHATTERED, hits == 1 ? 3 : 2, hits - 1); // cracks spreading
            apply(world, arm, arm.guard().sway(hits * 5, 1.2), 1); // knocked
            go(arm, arm.guard(), 6, 2, false);
            CoppercaGuards.shake(world, at, 4, 0.3F);
            return;
        }
        breakArm(world, arm, at);
        IllusionerFloatingHands.spawn(world, fight.arena, arms.floating, arm.rig, arm.angle); // the arm crumbles, the hand shoots up and floats
        arm.rig = null;
        IllusionerHandWall.remove(world, arms.wall);
        discardHitbox(world, arms);
        arms.exposed = true;
        IllusionerMinions.spawnStrayEvoker(world, fight, fight.arena.surface(at.x, at.z)); // out of the broken hand
        if (world.getEntity(fight.id) instanceof MobEntity boss) {
            IllusionerBlade.start(world, boss, fight.arena); // and the ice line sweeps the arena
            if (standing(arms).isEmpty()) { // the last one: it fights loose
                IllusionerLastStand.start(world, boss, fight);
            }
        }
        CoppercaDisplays.playSound(world, at, "minecraft:entity.illusioner.hurt", 3F, 0.6F);
    }

    // It took its hit (IllusionerBoss AFTER_DAMAGE): it moves on to another arm.
    static void struck(ServerWorld world, IllusionerBoss.Fight fight, MobEntity boss) {
        if (fight.arms.exposed && !fight.arms.loose) {
            move(world, boss, fight);
        }
    }

    // To a random other arm still standing (the guard hand there comes down in front of it).
    private static void move(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        List<Arm> left = arms.arms.stream().filter(arm -> arm.alive && arm.index != arms.guard).toList();
        boolean stays = arms.guard >= 0 && arms.arms.get(arms.guard).alive;
        if (left.isEmpty()) {
            if (stays) {
                guard(world, boss, fight, arms.guard, false); // the last one keeps guarding
            }
            return;
        }
        if (stays) {
            start(world, arms.arms.get(arms.guard), Action.NONE); // its old hand goes back up
        }
        guard(world, boss, fight, left.get(world.getRandom().nextInt(left.size())).index, true);
    }

    // vanish: it goes from another hand, hidden for a moment so the move is a clean jump (and the copy there comes back a little later).
    private static void guard(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, int index, boolean vanish) {
        Arms arms = fight.arms;
        Arm arm = arms.arms.get(index);
        int left = arms.guard;
        Vec3d from = boss.getPos();
        if (vanish) { // under the floor first, then on to the new hand (tickFive): clients snap it both times
            if (arms.reappear <= REAPPEAR - HOP) { // not under the floor already
                CoppercaDisplays.particle(world, ParticleTypes.CLOUD, from.x, from.y + 1, from.z, 20, 0.4, 0.8, 0.4, 0.05);
                boss.refreshPositionAndAngles(from.x, from.y - HIDE, from.z, boss.getYaw(), 0);
            }
            boss.setCustomNameVisible(false); // name tags show through blocks
            arms.reappear = REAPPEAR;
        } else {
            CoppercaDisplays.particle(world, ParticleTypes.CLOUD, from.x, from.y + 1, from.z, 20, 0.4, 0.8, 0.4, 0.05);
            boss.refreshPositionAndAngles(arm.stand.x, arm.stand.y, arm.stand.z, yawToMiddle(arm), 0);
            CoppercaDisplays.particle(world, ParticleTypes.CLOUD, arm.stand.x, arm.stand.y + 1, arm.stand.z, 20, 0.4, 0.8, 0.4, 0.05);
        }
        boss.setVelocity(Vec3d.ZERO);
        CoppercaDisplays.playSound(world, arm.stand, "minecraft:entity.illusioner.mirror_move", 3F, 0.8F);
        arms.guard = index;
        arms.exposed = false;
        arms.moveAt = arms.age + GUARD_TICKS;
        IllusionerHandWall.remove(world, arms.wall);
        unsnow(world, arm);
        start(world, arm, Action.GUARD);
        discardHitbox(world, arms);
        InteractionEntity box = new InteractionEntity(EntityType.INTERACTION, world); // the whole hand round it, from any side
        box.setInteractionWidth((float) HITBOX);
        box.setInteractionHeight((float) HITBOX_HEIGHT);
        box.setResponse(true);
        box.addCommandTag(HITBOX_TAG);
        box.refreshPositionAndAngles(arm.stand.x, arm.stand.y, arm.stand.z, 0, 0);
        world.spawnEntity(box);
        arms.hitbox = box.getUuid();
        if (vanish) {
            IllusionerClones.moveTo(world, arms.clones, left, index);
        } else {
            IllusionerClones.layout(world, boss, fight);
        }
    }

    private static void discardHitbox(ServerWorld world, Arms arms) {
        if (arms.hitbox != null && world.getEntity(arms.hitbox) != null) {
            world.getEntity(arms.hitbox).discard();
        }
        arms.hitbox = null;
    }

    static float yawToMiddle(Arm arm) {
        return (float) Math.toDegrees(Math.atan2(arm.out.x, -arm.out.z)); // facing -out
    }

    static List<Arm> standing(Arms arms) {
        return arms.arms.stream().filter(arm -> arm.alive).toList();
    }

    private static List<Arm> idle(Arms arms) {
        return arms.arms.stream().filter(arm -> arm.alive && arm.rig != null && arm.action == Action.NONE).toList();
    }

    // count idle arms wind up over their snowed slices, nearest to a player first.
    private static void slams(ServerWorld world, IllusionerBoss.Fight fight, int count) {
        List<Arm> idle = new ArrayList<>(idle(fight.arms));
        List<ServerPlayerEntity> players = IllusionerBoss.fighters(world, fight);
        idle.sort((a, b) -> Double.compare(nearest(a, players), nearest(b, players)));
        for (int n = 0; n < count && !idle.isEmpty(); n++) {
            start(world, idle.remove(n == 0 || idle.size() == 1 ? 0 : world.getRandom().nextInt(idle.size())), Action.SLAM);
        }
    }

    private static double nearest(Arm arm, List<ServerPlayerEntity> players) {
        return players.stream().mapToDouble(player -> player.getPos().distanceTo(arm.slam)).min().orElse(Double.MAX_VALUE);
    }

    // count idle arms reach up into the sky and shake; hail falls on the arena.
    private static void summon(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, int count, int spots) {
        Random random = world.getRandom();
        List<Arm> idle = new ArrayList<>(idle(fight.arms));
        for (int n = 0; n < count && !idle.isEmpty(); n++) {
            start(world, idle.remove(random.nextInt(idle.size())), Action.SUMMON);
        }
        hail(world, boss, fight, spots);
        CoppercaDisplays.playSound(world, fight.arena.centre, "minecraft:entity.evoker.prepare_summon", 5F, 0.6F);
    }

    // Ice falls on random spots, and near each player.
    private static void hail(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, int spots) {
        Random random = world.getRandom();
        PupilArena arena = fight.arena;
        List<Vec3d> floors = new ArrayList<>();
        for (int i = 0; i < spots; i++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = Math.sqrt(random.nextDouble()) * (arena.radius - 2);
            floors.add(block(arena, arena.centre.x + Math.cos(angle) * distance, arena.centre.z + Math.sin(angle) * distance));
        }
        for (ServerPlayerEntity player : IllusionerBoss.fighters(world, fight)) {
            for (int i = 0; i < 2; i++) {
                floors.add(block(arena, player.getX() + random.nextInt(5) - 2, player.getZ() + random.nextInt(5) - 2));
            }
        }
        PupilIceRain.rain(world, boss, floors);
    }

    private static Vec3d block(PupilArena arena, double x, double z) {
        return arena.surface(Math.floor(x) + 0.5, Math.floor(z) + 0.5);
    }

    private static void start(ServerWorld world, Arm arm, Action action) {
        arm.action = action;
        arm.t = 0;
        if (action == Action.NONE && arm.rig != null) {
            go(arm, arm.rest(), 20, 2, false);
        }
    }

    // A move to a pose over length ticks, re-posed every step ticks (eased in for a slam, smooth otherwise).
    private static void go(Arm arm, Pose to, int length, int step, boolean easeIn) {
        arm.from = arm.pose;
        arm.to = to;
        arm.moveAge = 0;
        arm.moveLength = length;
        arm.step = step;
        arm.easeIn = easeIn;
    }

    private static boolean moving(Arm arm) {
        return arm.to != null && arm.moveAge < arm.moveLength;
    }

    // Fingers are only re-posed when their direction or curl changes: re-sending them every step made them jitter.
    private static void apply(ServerWorld world, Arm arm, Pose pose, int duration) {
        Pose before = arm.pose;
        arm.pose = pose;
        if (before == null || !before.fingers().equals(pose.fingers()) || before.curl() != pose.curl() || !before.thumb().equals(pose.thumb())) {
            arm.rig.turn(pose.fingers(), pose.thumb());
            arm.rig.curl(world, pose.curl(), duration);
        }
        arm.rig.move(world, arm.rig.holding(pose.palm()), duration);
    }

    private static void tickArms(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        for (Arm arm : arms.arms) {
            if (!arm.alive || arm.rig == null) {
                continue;
            }
            if (moving(arm)) {
                arm.moveAge++;
                if (arm.moveAge % arm.step == 0 || arm.moveAge >= arm.moveLength) {
                    double t = Math.min(1, arm.moveAge / (double) arm.moveLength);
                    apply(world, arm, arm.from.lerp(arm.to, arm.easeIn ? t * t * t : CoppercaDisplays.smooth(t)), arm.step);
                }
            }
            act(world, boss, fight, arm);
        }
        arms.rising.removeIf(cube -> {
            int age = ++cube.age()[0];
            if (age == 1) {
                Entity display = world.getEntity(cube.id());
                if (display != null) {
                    CoppercaDisplays.move(world, cube.id(), display.getPos().add(0, 26, 0));
                }
            }
            if (age >= 15) {
                CoppercaDisplays.discard(world, cube.id());
                return true;
            }
            return false;
        });
    }

    private static void act(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, Arm arm) {
        int t = arm.t++;
        Random random = world.getRandom();
        switch (arm.action) {
            case NONE -> {
                if (t > 20 && t % 60 == 0) { // breathing
                    Pose rest = arm.rest();
                    go(arm, new Pose(rest.palm().add(0, (t / 60) % 2 == 0 ? 0.8 : 0, 0), rest.fingers(), rest.curl(), rest.thumb()), 50, 2, false);
                }
            }
            case SLAM -> {
                if (t == 0) {
                    snow(world, fight.arena, arm);
                    go(arm, arm.windup(), WINDUP, 2, false);
                    CoppercaDisplays.playSound(world, arm.slam, "minecraft:block.powder_snow.place", 3F, 0.5F);
                    CoppercaDisplays.playSound(world, arm.root, "minecraft:entity.evoker.prepare_attack", 3F, 0.6F);
                } else if (t > WINDUP && t < WARN && t % 2 == 0) { // trembling over the snowed slice
                    apply(world, arm, arm.windup().sway(t, 0.35), 2);
                    sliceParticles(world, fight.arena, arm);
                    if (t % 8 == 0) {
                        CoppercaDisplays.playSound(world, arm.slam, "minecraft:block.note_block.basedrum", 2F, 0.5F + t * 0.02F);
                    }
                } else if (t == WARN) {
                    go(arm, arm.slammed(), SLAM, 1, true);
                    CoppercaDisplays.playSound(world, arm.root, "minecraft:entity.illusioner.cast_spell", 3F, 0.5F);
                } else if (t == WARN + SLAM) {
                    smash(world, boss, fight, arm);
                } else if (t == WARN + SLAM + HOLD) {
                    unsnow(world, arm);
                    go(arm, arm.rest(), BACK, 2, false);
                } else if (t >= WARN + SLAM + HOLD + BACK) {
                    arm.action = Action.NONE;
                    arm.t = 1;
                }
            }
            case SUMMON, SKY -> {
                if (t == 0) {
                    go(arm, arm.sky(), RAISE, 2, false);
                    CoppercaDisplays.playSound(world, arm.root, "minecraft:entity.illusioner.prepare_mirror", 3F, 0.7F);
                } else if (t > RAISE && (arm.action == Action.SKY || t < RAISE + SHAKE)) {
                    if (t % 2 == 0) {
                        apply(world, arm, arm.sky().sway(t, 0.3), 2);
                    }
                    if (t % 3 == 0) { // ice cubes summoned in the palm fly up into the sky
                        Vec3d palm = arm.sky().palm().subtract(arm.out.multiply(1.5));
                        float size = 0.5F + random.nextFloat() * 0.4F;
                        UUID id = CoppercaDisplays.summonBlock(world, palm.add((random.nextDouble() - 0.5) * 3, 0, (random.nextDouble() - 0.5) * 3),
                                random.nextBoolean() ? BITS_STATE : CRACKED, IllusionerBoss.FX_TAG, BossProjectiles.spinTransform(size, random.nextFloat() * 6, true), 14);
                        fight.arms.rising.add(new Rising(id, new int[1]));
                        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, palm.x, palm.y, palm.z, 10, 2, 2, 2, -0.2);
                    }
                    if (t % 8 == 0) {
                        CoppercaDisplays.playSound(world, arm.sky().palm(), "minecraft:block.glass.place", 2.5F, 0.6F + random.nextFloat() * 0.4F);
                    }
                } else if (arm.action == Action.SUMMON && t == RAISE + SHAKE) {
                    start(world, arm, Action.NONE);
                }
            }
            case GUARD -> {
                if (t == 0) { // comes down round it
                    arm.hits = 0;
                    go(arm, arm.guard(), 14, 2, false);
                } else if (t == 14 && fight.arms.wall.isEmpty()) { // round it now: it can't be walked through
                    fight.arms.wall.addAll(IllusionerHandWall.place(world, arm.stand));
                }
            }
        }
    }

    // The arm's slice of the floor (between its two blue lines, from SLICE_INNER to the rim) turns to snow: where the hand will land.
    private static void snow(ServerWorld world, PupilArena arena, Arm arm) {
        int cx = MathHelper.floor(arena.centre.x), cz = MathHelper.floor(arena.centre.z), r = arena.radius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (inSlice(arm, dx + 0.5, dz + 0.5, r - 1.5)) {
                    BlockPos pos = new BlockPos(cx + dx, arena.floorY, cz + dz);
                    BlockState state = world.getBlockState(pos);
                    if (PupilArena.isIce(state)) {
                        arm.snowed.put(pos, state);
                        world.setBlockState(pos, SNOW, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                    }
                }
            }
        }
    }

    private static void unsnow(ServerWorld world, Arm arm) {
        arm.snowed.forEach((pos, state) -> {
            if (world.getBlockState(pos).isOf(SNOW.getBlock())) {
                world.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
        });
        arm.snowed.clear();
    }

    // dx, dz from the middle: in this arm's slice, from SLICE_INNER out to 'outer'.
    private static boolean inSlice(Arm arm, double dx, double dz, double outer) {
        double distance = Math.hypot(dx, dz);
        if (distance < SLICE_INNER || distance > outer) {
            return false;
        }
        return Math.abs(MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx) - arm.angle))) <= 180.0 / COUNT;
    }

    private static void sliceParticles(ServerWorld world, PupilArena arena, Arm arm) {
        Random random = world.getRandom();
        for (int i = 0; i < 10; i++) {
            double angle = arm.angle + (random.nextDouble() - 0.5) * 2 * Math.PI / COUNT, distance = SLICE_INNER + random.nextDouble() * (arena.radius - SLICE_INNER);
            Vec3d at = arena.surface(arena.centre.x + Math.cos(angle) * distance, arena.centre.z + Math.sin(angle) * distance);
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 0.2, at.z, 1, 0.1, 0.4, 0.1, 0.02);
        }
    }

    // The hand hits its slice: everyone on it is hit and thrown, the floor pops round the hand.
    private static void smash(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, Arm arm) {
        PupilArena arena = fight.arena;
        Vec3d at = arm.slam;
        RaverphalasRoar.popAround(world, BlockPos.ofFloored(at.x, arena.floorY, at.z), POP_RADIUS);
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, BITS_STATE), at.x, at.y + 0.3, at.z, 120, 4, 0.4, 4, 0.4);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 0.3, at.z, 80, 6, 0.4, 6, 0.25);
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 6, 3, 0.3, 3, 0);
        CoppercaDisplays.playSound(world, at, "minecraft:item.mace.smash_ground_heavy", 5F, 0.5F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.generic.explode", 3F, 0.6F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 4F, 0.4F);
        CoppercaGuards.shake(world, at, 14, 0.8F);
        for (ServerPlayerEntity player : IllusionerBoss.fighters(world, fight)) {
            double dx = player.getX() - arena.centre.x, dz = player.getZ() - arena.centre.z;
            boolean onSlice = inSlice(arm, dx, dz, arena.radius + 1.5) && player.getY() < arena.floorY + 4;
            if (onSlice || player.getPos().distanceTo(at) < 4) {
                player.damage(world, IllusionerBoss.frost(world, "ice_hand"), SLAM_DAMAGE);
                player.addVelocity(arm.out.x * 0.4, 0.9, arm.out.z * 0.4);
                player.velocityModified = true;
            }
        }
    }

    // The guard hand is broken off: a flash, shards flung out, its cube bursts. The arm is gone for good (it crumbles as the hand leaves it: IllusionerFloatingHands).
    private static void breakArm(ServerWorld world, Arm arm, Vec3d at) {
        arm.alive = false;
        unsnow(world, arm);
        Random random = world.getRandom();
        CoppercaDisplays.particle(world, ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, CUBE_STATE), at.x, at.y, at.z, 150, 2.5, 3, 2.5, 0.5);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 100, 3, 3, 3, 0.4);
        for (int i = 0; i < 16; i++) { // shards
            double angle = random.nextDouble() * Math.PI * 2;
            Vec3d velocity = new Vec3d(Math.cos(angle) * (0.3 + random.nextDouble() * 0.4), 0.3 + random.nextDouble() * 0.5, Math.sin(angle) * (0.3 + random.nextDouble() * 0.4));
            float size = 0.4F + random.nextFloat() * 0.7F;
            UUID shard = BossProjectiles.summonBlock(world, at, random.nextBoolean() ? CUBE_STATE : CRACKED, size);
            BossProjectiles.launch(world, shard, true, size, 0.3F + random.nextFloat() * 0.3F, at, velocity, 0.06, (w, player, impact) -> {
            }, (w, impact) -> CoppercaDisplays.particle(w, new BlockStateParticleEffect(ParticleTypes.BLOCK, BITS_STATE), impact.x, impact.y + 0.2, impact.z, 8, 0.2, 0.1, 0.2, 0.1));
        }
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, CUBE_STATE), arm.cube.x, arm.cube.y, arm.cube.z, 80, 1.5, 1.5, 1.5, 0.3);
        CoppercaDisplays.discard(world, arm.cubeId);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 5F, 0.4F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.generic.explode", 4F, 0.7F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.amethyst_cluster.break", 4F, 0.5F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.zombie_villager.cure", 1.5F, 1.6F);
        CoppercaGuards.shake(world, at, 16, 0.9F);
    }

    static void clear(ServerWorld world, Arms arms) {
        for (Arm arm : arms.arms) {
            unsnow(world, arm);
            if (arm.rig != null) {
                arm.rig.discard(world);
            }
            CoppercaDisplays.discard(world, arm.cubeId);
        }
        arms.arms.clear();
        IllusionerFloatingHands.clear(world, arms.floating);
        IllusionerLastStand.clear(world, arms);
        IllusionerHandWall.remove(world, arms.wall);
        arms.rising.forEach(cube -> CoppercaDisplays.discard(world, cube.id()));
        arms.rising.clear();
        discardHitbox(world, arms);
        if (arms.clones != null) {
            IllusionerClones.clear(world, arms.clones);
        }
    }
}
