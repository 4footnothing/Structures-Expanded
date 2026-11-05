package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceHand;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceRain;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Phases 4-5: ten blue ice cubes on the arena's rim, a giant frozen arm (PupilIceHand.Rig, 2.2x the Pupil's hand) out of each.
// Phase 4 starts with them bursting out and slamming down together. Then every 4s two or three hands slam the floor (at a player in
// reach, else anywhere in front of them), popping it up round the hit like Raverphalas's slam; 2s after each slam, three others
// raise their hands to the middle, palms open, and shake while hail is called down all over the arena (PupilIceRain, a warning line
// under each block). Phase 5 (IllusionerClones): the Illusioner and nine copies stand under the arms; its own arm's hand stands up in
// front of it. Three hits break that hand (and the arm), then one melee hit on the Illusioner counts and it moves to another arm;
// after 15s it moves anyway. Each hit takes its health divided by the hands left, so the last hand's hit kills it.
final class IllusionerArms {

    static final int COUNT = 10;
    private static final float SCALE = 2.2F, CUBE = 3F;
    private static final double CUBE_IN = 2, STAND_IN = 7.5, SHIELD_OUT = 2.6, REACH = 18; // from the rim inwards
    private static final int SLAM_EVERY = 80, SUMMON_OFFSET = 40, SLAMMERS = 3, SUMMONERS = 3;
    private static final int HAIL_SPOTS = 34, HAIL_EVERY = 30, HAIL_SPOTS_FIVE = 12, GUARD_TICKS = 300, SHIELD_HITS = 3;
    private static final float SLAM_DAMAGE = 10;
    private static final double SLAM_RADIUS = 3.5;
    private static final int POP_RADIUS = 6;
    private static final String HITBOX_TAG = "illusioner_hand";
    private static final BlockState CUBE_STATE = Blocks.BLUE_ICE.getDefaultState(), BITS_STATE = Blocks.PACKED_ICE.getDefaultState();

    private enum Action { IDLE, SLAM, SUMMON, GUARD }

    static final class Arm {
        final int index;
        final Vec3d out;    // level, outwards from the middle
        final Vec3d cube;   // the cube's centre
        final Vec3d root;   // where the arm leaves the cube
        final Vec3d stand;  // phase 5: where an Illusioner stands under it
        UUID cubeId;
        PupilIceHand.Rig rig;
        boolean alive = true;
        Action action = Action.IDLE;
        int t;
        Vec3d target;

        Arm(PupilArena arena, int index) {
            this.index = index;
            double angle = index * 2 * Math.PI / COUNT + Math.PI / COUNT;
            this.out = new Vec3d(Math.cos(angle), 0, Math.sin(angle));
            Vec3d floor = arena.surface(arena.centre.x, arena.centre.z);
            this.cube = floor.add(out.multiply(arena.radius - CUBE_IN)).add(0, CUBE / 2, 0);
            this.root = cube.add(0, CUBE / 2 - 0.3, 0);
            this.stand = floor.add(out.multiply(arena.radius - STAND_IN));
        }

        Vec3d idle() {
            return root.subtract(out.multiply(5)).add(0, 7, 0);
        }

        Vec3d raised() {
            return root.subtract(out.multiply(4)).add(0, 12, 0);
        }
    }

    static final class Arms {
        final List<Arm> arms = new ArrayList<>();
        IllusionerClones.Clones clones;
        int age, guard = -1, hits, moveAt;
        boolean exposed;
        UUID hitbox;
    }

    static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (entity instanceof InteractionEntity box && box.getCommandTags().contains(HITBOX_TAG) && world instanceof ServerWorld server) {
                for (IllusionerBoss.Fight fight : IllusionerBoss.fights()) {
                    if (fight.world == server && fight.arms != null && box.getUuid().equals(fight.arms.hitbox)) {
                        hitShield(server, fight, player.getPos());
                    }
                }
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });
    }

    static Arms create() {
        return new Arms();
    }

    static boolean exposed(Arms arms) {
        return arms != null && arms.exposed;
    }

    // Phase 5: the share of its health one hit takes (the hands left, counting the one just broken).
    static float hitShare(Arms arms) {
        return 1F / (1 + (int) arms.arms.stream().filter(arm -> arm.alive).count());
    }

    // Phase 4's start, by its age: cubes appear on the rim, arms burst out of them, rise and all slam down together.
    static void rise(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, int age) {
        Arms arms = fight.arms;
        PupilArena arena = fight.arena;
        if (age == 20) {
            for (int i = 0; i < COUNT; i++) {
                Arm arm = new Arm(arena, i);
                arm.cubeId = CoppercaDisplays.summonBlock(world, arm.cube, CUBE_STATE, IllusionerBoss.FX_TAG,
                        CoppercaDisplays.transform(new float[] {CUBE, CUBE, CUBE}, new float[] {-CUBE / 2, -CUBE / 2, -CUBE / 2}, 0), 1);
                arms.arms.add(arm);
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, arm.cube.x, arm.cube.y, arm.cube.z, 40, 1.5, 1.5, 1.5, 0.1);
            }
            CoppercaDisplays.playSound(world, arena.centre, "minecraft:block.glass.place", 4F, 0.4F);
        }
        if (age == 35) {
            for (Arm arm : arms.arms) {
                arm.rig = new PupilIceHand.Rig(world, arm.root, arm.out.negate(), SCALE, IllusionerBoss.FX_TAG);
                pose(world, arm, arm.raised(), 0.1, 8);
                CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, BITS_STATE), arm.root.x, arm.root.y, arm.root.z, 40, 1.2, 0.5, 1.2, 0.3);
            }
            CoppercaDisplays.playSound(world, arena.centre, "minecraft:entity.evoker.prepare_attack", 4F, 0.5F);
            CoppercaDisplays.playSound(world, arena.centre, "minecraft:block.amethyst_block.break", 4F, 0.5F);
            CoppercaGuards.shake(world, arena.centre, 10, 0.4F);
        }
        if (age == 58) {
            for (Arm arm : arms.arms) {
                start(arm, Action.SLAM, arena.surface(arm.root.x, arm.root.z).subtract(arm.out.multiply(10)));
                arm.t = 9; // straight into the slam: they're already up
            }
        }
        if (age >= 58) {
            tickArms(world, boss, fight);
        }
    }

    // Phase 4: slams and hail on their timers.
    static void tickFour(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        arms.age++;
        if (arms.age % SLAM_EVERY == 0) {
            slams(world, fight, SLAMMERS);
        }
        if (arms.age % SLAM_EVERY == SUMMON_OFFSET) {
            summon(world, boss, fight, SUMMONERS, HAIL_SPOTS);
        }
        tickArms(world, boss, fight);
    }

    // Phase 5's start: the Illusioner and its copies take their places under the arms; one hand guards it.
    static void split(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        arms.clones = new IllusionerClones.Clones();
        guard(world, boss, fight, world.getRandom().nextInt(COUNT));
    }

    // Phase 5: the guard hand, its 15s, other arms slamming, hail all the time.
    static void tickFive(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        arms.age++;
        Arm guard = arms.guard >= 0 ? arms.arms.get(arms.guard) : null;
        if (guard != null && boss.getPos().squaredDistanceTo(guard.stand) > 0.1) { // it holds its spot
            boss.refreshPositionAndAngles(guard.stand.x, guard.stand.y, guard.stand.z, yawToMiddle(guard), 0);
            boss.setVelocity(Vec3d.ZERO);
        }
        if (arms.exposed && arms.age % 4 == 0) { // a ring of frost round it while it can be hit
            for (int i = 0; i < 12; i++) {
                double angle = i * Math.PI / 6 + arms.age * 0.1;
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, boss.getX() + Math.cos(angle) * 1.2, boss.getY() + 1, boss.getZ() + Math.sin(angle) * 1.2);
            }
        }
        if (arms.age >= arms.moveAt) {
            move(world, boss, fight);
        }
        if (arms.age % 100 == 50) {
            slams(world, fight, 2);
        }
        if (arms.age % HAIL_EVERY == 0) {
            hail(world, boss, fight, HAIL_SPOTS_FIVE);
        }
        IllusionerClones.tick(world, boss, fight);
        tickArms(world, boss, fight);
    }

    // The guard hand was hit.
    private static void hitShield(ServerWorld world, IllusionerBoss.Fight fight, Vec3d from) {
        Arms arms = fight.arms;
        if (arms.guard < 0 || arms.exposed) {
            return;
        }
        Arm arm = arms.arms.get(arms.guard);
        Vec3d at = palm(arm, fight.arena);
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, BITS_STATE), at.x, at.y, at.z, 30, 1.5, 2, 1.5, 0.2);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.hit", 3F, 0.5F + arms.hits * 0.2F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.amethyst_block.hit", 3F, 0.6F);
        if (++arms.hits < SHIELD_HITS) {
            arm.rig.move(world, arm.rig.holding(at.add(arm.out.multiply(0.4))), 2); // knocked back a little
            return;
        }
        breakArm(world, arm); // the hand shatters: it can be hit now
        discardHitbox(world, arms);
        arms.exposed = true;
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 4F, 0.5F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.illusioner.hurt", 3F, 0.6F);
        CoppercaGuards.shake(world, at, 10, 0.6F);
    }

    // It took its hit (IllusionerBoss AFTER_DAMAGE): it moves on to another arm.
    static void struck(ServerWorld world, IllusionerBoss.Fight fight, MobEntity boss) {
        if (fight.arms.exposed) {
            move(world, boss, fight);
        }
    }

    // To a random other arm still standing (the guard hand there stands up in front of it).
    private static void move(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Arms arms = fight.arms;
        List<Arm> left = arms.arms.stream().filter(arm -> arm.alive && arm.index != arms.guard).toList();
        if (arms.guard >= 0 && arms.arms.get(arms.guard).alive) {
            start(arms.arms.get(arms.guard), Action.IDLE, null); // its old hand goes back to waiting
        }
        if (left.isEmpty()) {
            if (arms.guard >= 0 && arms.arms.get(arms.guard).alive) {
                guard(world, boss, fight, arms.guard); // the last one keeps guarding
            }
            return;
        }
        guard(world, boss, fight, left.get(world.getRandom().nextInt(left.size())).index);
    }

    private static void guard(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, int index) {
        Arms arms = fight.arms;
        Arm arm = arms.arms.get(index);
        Vec3d from = boss.getPos();
        CoppercaDisplays.particle(world, ParticleTypes.CLOUD, from.x, from.y + 1, from.z, 20, 0.4, 0.8, 0.4, 0.05);
        boss.refreshPositionAndAngles(arm.stand.x, arm.stand.y, arm.stand.z, yawToMiddle(arm), 0);
        boss.setVelocity(Vec3d.ZERO);
        CoppercaDisplays.particle(world, ParticleTypes.CLOUD, arm.stand.x, arm.stand.y + 1, arm.stand.z, 20, 0.4, 0.8, 0.4, 0.05);
        CoppercaDisplays.playSound(world, arm.stand, "minecraft:entity.illusioner.mirror_move", 3F, 0.8F);
        arms.guard = index;
        arms.hits = 0;
        arms.exposed = false;
        arms.moveAt = arms.age + GUARD_TICKS;
        start(arm, Action.GUARD, null);
        discardHitbox(world, arms);
        Vec3d at = palm(arm, fight.arena);
        InteractionEntity box = new InteractionEntity(EntityType.INTERACTION, world);
        box.setInteractionWidth(SCALE * 3);
        box.setInteractionHeight(SCALE * 3);
        box.setResponse(true);
        box.addCommandTag(HITBOX_TAG);
        box.refreshPositionAndAngles(at.x, at.y - SCALE * 1.5, at.z, 0, 0);
        world.spawnEntity(box);
        arms.hitbox = box.getUuid();
        IllusionerClones.layout(world, boss, fight);
    }

    private static void discardHitbox(ServerWorld world, Arms arms) {
        if (arms.hitbox != null && world.getEntity(arms.hitbox) != null) {
            world.getEntity(arms.hitbox).discard();
        }
        arms.hitbox = null;
    }

    // The guard hand's palm: standing up in front of the Illusioner, facing the middle.
    private static Vec3d palm(Arm arm, PupilArena arena) {
        return arm.stand.subtract(arm.out.multiply(SHIELD_OUT)).add(0, SCALE * 1.5, 0);
    }

    static float yawToMiddle(Arm arm) {
        return (float) Math.toDegrees(Math.atan2(arm.out.x, -arm.out.z)); // facing -out
    }

    static List<Arm> standing(Arms arms) {
        return arms.arms.stream().filter(arm -> arm.alive).toList();
    }

    // count idle arms slam: at the nearest player in their reach, else somewhere in front of them.
    private static void slams(ServerWorld world, IllusionerBoss.Fight fight, int count) {
        Random random = world.getRandom();
        List<Arm> idle = new ArrayList<>(fight.arms.arms.stream().filter(arm -> arm.alive && arm.action == Action.IDLE).toList());
        List<ServerPlayerEntity> players = IllusionerBoss.fighters(world, fight);
        for (int n = 0; n < count && !idle.isEmpty(); n++) {
            Arm arm = idle.remove(random.nextInt(idle.size()));
            Vec3d target = null;
            for (ServerPlayerEntity player : players) {
                if (player.getPos().distanceTo(arm.root) <= REACH && (target == null || player.getPos().distanceTo(arm.root) < target.distanceTo(arm.root))) {
                    target = fight.arena.surface(player.getX(), player.getZ());
                }
            }
            if (target == null) {
                double sideways = (random.nextDouble() - 0.5) * 8;
                Vec3d side = new Vec3d(-arm.out.z, 0, arm.out.x).multiply(sideways);
                target = fight.arena.surface(arm.root.x, arm.root.z).subtract(arm.out.multiply(8 + random.nextDouble() * 6)).add(side);
            }
            start(arm, Action.SLAM, target);
        }
    }

    // count idle arms raise their hands to the middle and shake; hail is called down all over the arena.
    private static void summon(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, int count, int spots) {
        Random random = world.getRandom();
        List<Arm> idle = new ArrayList<>(fight.arms.arms.stream().filter(arm -> arm.alive && arm.action == Action.IDLE).toList());
        for (int n = 0; n < count && !idle.isEmpty(); n++) {
            start(idle.remove(random.nextInt(idle.size())), Action.SUMMON, null);
        }
        hail(world, boss, fight, spots);
        CoppercaDisplays.playSound(world, fight.arena.centre, "minecraft:entity.evoker.prepare_summon", 4F, 0.6F);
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

    // The middle of a block's top on the arena floor.
    private static Vec3d block(PupilArena arena, double x, double z) {
        return arena.surface(Math.floor(x) + 0.5, Math.floor(z) + 0.5);
    }

    private static void start(Arm arm, Action action, Vec3d target) {
        arm.action = action;
        arm.t = 0;
        arm.target = target;
    }

    // Each arm's move, one tick.
    private static void tickArms(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        for (Arm arm : fight.arms.arms) {
            if (arm.alive && arm.rig != null) {
                step(world, boss, fight, arm);
            }
        }
    }

    private static void step(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, Arm arm) {
        int t = arm.t++;
        Random random = world.getRandom();
        switch (arm.action) {
            case IDLE -> {
                if (t == 0) {
                    pose(world, arm, arm.idle(), 0.35, 10);
                } else if (t % 40 == 0) { // breathing
                    pose(world, arm, arm.idle().add(0, (t / 40) % 2 == 0 ? 0.6 : -0.3, 0), 0.35, 40);
                }
            }
            case SLAM -> {
                if (t == 0) {
                    pose(world, arm, arm.raised(), 0.15, 8);
                    CoppercaDisplays.playSound(world, arm.root, "minecraft:entity.evoker.prepare_attack", 2F, 0.6F);
                } else if (t == 10) {
                    arm.rig.aim(arm.target);
                    arm.rig.curl(world, 0.1, 3);
                    arm.rig.move(world, arm.rig.holding(arm.target.add(0, 0.25, 0)), 3);
                } else if (t == 13) {
                    smash(world, boss, arm.target);
                } else if (t == 26) {
                    start(arm, Action.IDLE, null);
                }
            }
            case SUMMON -> {
                if (t == 0) {
                    arm.rig.turn(new Vec3d(0, 1, 0).subtract(arm.out.multiply(0.25)));
                    arm.rig.curl(world, 0, 8);
                    arm.rig.move(world, arm.rig.holding(arm.raised()), 8);
                } else if (t > 8 && t < 40 && t % 2 == 0) { // shaking, ice gathering into the palm
                    Vec3d at = arm.raised().add((random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.5);
                    arm.rig.move(world, arm.rig.holding(at), 2);
                    Vec3d palm = arm.raised().subtract(arm.out.multiply(1.5));
                    CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, palm.x, palm.y, palm.z, 8, 2, 2, 2, -0.15);
                    CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, BITS_STATE), palm.x, palm.y, palm.z, 3, 1, 1, 1, 0.05);
                    if (t % 8 == 0) {
                        CoppercaDisplays.playSound(world, palm, "minecraft:block.glass.place", 2F, 0.6F + random.nextFloat() * 0.4F);
                    }
                } else if (t == 40) {
                    start(arm, Action.IDLE, null);
                }
            }
            case GUARD -> {
                if (t == 0) {
                    Vec3d at = palm(arm, fight.arena);
                    arm.rig.turn(new Vec3d(0, 1, 0));
                    arm.rig.curl(world, 0, 6);
                    arm.rig.move(world, arm.rig.holding(at), 6);
                }
            }
        }
    }

    // Hand and arm turned along the arm to this held point, fingers curled this much.
    private static void pose(ServerWorld world, Arm arm, Vec3d at, double curl, int duration) {
        arm.rig.aim(at);
        arm.rig.curl(world, curl, duration);
        arm.rig.move(world, at, duration);
    }

    // A hand hits the floor: damage close by, the floor pops up round it.
    private static void smash(ServerWorld world, MobEntity boss, Vec3d at) {
        BlockPos ground = BlockPos.ofFloored(at.x, at.y - 1, at.z);
        RaverphalasRoar.popAround(world, ground, POP_RADIUS);
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, BITS_STATE), at.x, at.y + 0.3, at.z, 80, 2.5, 0.3, 2.5, 0.3);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 0.3, at.z, 50, 3, 0.3, 3, 0.15);
        CoppercaDisplays.playSound(world, at, "minecraft:item.mace.smash_ground_heavy", 4F, 0.5F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 3F, 0.4F);
        CoppercaGuards.shake(world, at, 10, 0.6F);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, at, SLAM_RADIUS + 1)) {
            if (Math.hypot(player.getX() - at.x, player.getZ() - at.z) <= SLAM_RADIUS && Math.abs(player.getY() - at.y) < 2.5) {
                player.damage(world, world.getDamageSources().mobAttack(boss), SLAM_DAMAGE);
            }
        }
    }

    // The arm and its hand shatter, its cube bursts (phase 5 guard hand broken).
    private static void breakArm(ServerWorld world, Arm arm) {
        arm.alive = false;
        arm.rig.shatter(world);
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, CUBE_STATE), arm.cube.x, arm.cube.y, arm.cube.z, 60, 1.5, 1.5, 1.5, 0.3);
        CoppercaDisplays.discard(world, arm.cubeId);
    }

    static void clear(ServerWorld world, Arms arms) {
        for (Arm arm : arms.arms) {
            if (arm.rig != null) {
                arm.rig.discard(world);
            }
            CoppercaDisplays.discard(world, arm.cubeId);
        }
        arms.arms.clear();
        discardHitbox(world, arms);
        if (arms.clones != null) {
            IllusionerClones.clear(world, arms.clones);
        }
    }
}
