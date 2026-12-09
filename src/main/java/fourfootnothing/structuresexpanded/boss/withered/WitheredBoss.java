package fourfootnothing.structuresexpanded.boss.withered;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.BossTimers;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// The Withered (wither skeleton, tag the_withered): rises in a nether fortress after 50 wither skeleton kills there (WitheredSummoning).
// Full netherite, 200 HP, structure-boss immunities + no projectile damage (StructureBosses), Smite does nothing (data/minecraft/enchantment/smite.json).
// Above 60%: two hovering skulls shoot wither skulls every 5s (WitheredSkulls). 60-30%: + a wither skeleton every 10s (max 3, no skull drops)
// and a ground slam every 12s (WitheredSlam). Below 30%: the skulls become two netherite skeletons, he fires 3 skulls at once every 10s,
// spiral traps open near his target every 8s (WitheredSpiral), and the slam goes on. A shockwave between phases (WitheredPhaseShift).
// Stuck 3s (or in lava): digs toward a target in a gap too low for him (WitheredMining), else vanishes and comes back out of a spiral next to them.
// His fight (timers, phase, a vanish / phase shift / dig under way, open traps) is kept on him (FIGHT), so it is saved with him (BossSaves).
public class WitheredBoss {

    public static final String TAG = "the_withered";
    static final String BUILT_TAG = "withered_built"; // gear on and AI on (a /summon'ed one gets this on its first tick)
    static final String SPLIT_TAG = "withered_split"; // phase 3: his skulls left him
    public static final String MINION_TAG = "withered_minion", GUARD_TAG = "withered_skull_guard";
    static final EquipmentSlot[] SLOTS = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.MAINHAND};
    private static final Item[] GEAR = {Items.NETHERITE_BOOTS, Items.NETHERITE_LEGGINGS, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_HELMET, Items.NETHERITE_SWORD};
    private static final int SKULL_INTERVAL = 100, VOLLEY_INTERVAL = 200, MINION_INTERVAL = 200, SLAM_INTERVAL = 240, TRAP_INTERVAL = 160;
    private static final int MAX_MINIONS = 3, STUCK_CHECK = 20, STUCK_LIMIT = 60, VANISH_TICKS = 30;
    private static final int XP_MIN_LEVEL = 10, XP_MAX_LEVEL = 20;
    private static final double SLAM_REACH = 6;
    private static final float PHASE_TWO = 0.6F, PHASE_THREE = 0.3F; // 120 / 60 of 200 HP

    static final class Fight {
        private static final Codec<int[]> TIMERS = Codec.INT_STREAM.xmap(stream -> stream.toArray(), java.util.Arrays::stream);
        static final Codec<Fight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TIMERS.fieldOf("timers").forGetter(f -> new int[] {f.skull, f.volley, f.minion, f.slam, f.trap, f.stuck, f.vanish, f.shift, f.phase}),
                Codec.BOOL.fieldOf("mining").forGetter(f -> f.mining),
                Vec3d.CODEC.optionalFieldOf("destination").forGetter(f -> Optional.ofNullable(f.destination)),
                WitheredSpiral.Trap.CODEC.listOf().fieldOf("traps").forGetter(f -> f.traps)
        ).apply(instance, (timers, mining, destination, traps) -> {
            Fight f = new Fight();
            if (timers.length == 9) {
                f.skull = timers[0];
                f.volley = timers[1];
                f.minion = timers[2];
                f.slam = timers[3];
                f.trap = timers[4];
                f.stuck = timers[5];
                f.vanish = timers[6];
                f.shift = timers[7];
                f.phase = timers[8];
            }
            f.mining = mining;
            f.destination = destination.orElse(null);
            f.traps.addAll(traps);
            return f;
        }));

        @Nullable UUID[] skulls; // the two hovering skull displays (made again after a load)
        int skull, volley, minion, slam, trap, stuck, vanish, shift, phase; // phase 0: not seen yet
        boolean mining;
        @Nullable Vec3d lastPos, destination;
        final List<WitheredSpiral.Trap> traps = new ArrayList<>();

        Fight() {
            restart();
        }

        void restart() { // each attack first comes halfway through its interval
            skull = SKULL_INTERVAL / 2;
            volley = VOLLEY_INTERVAL / 2;
            minion = MINION_INTERVAL / 2;
            slam = SLAM_INTERVAL / 2;
            trap = TRAP_INTERVAL / 2;
            stuck = 0;
            lastPos = null;
        }
    }

    private static final AttachmentType<Fight> FIGHT = AttachmentRegistry.createPersistent(Structuresexpanded.id("withered_fight"), Fight.CODEC);

    private static Fight fight(MobEntity boss) {
        return boss.getAttachedOrCreate(FIGHT, Fight::new);
    }

    // Debug overlay: the running phase's attacks.
    public static String timers(MobEntity boss) {
        Fight fight = boss.getAttached(FIGHT);
        if (fight == null || fight.phase == 0) {
            return "";
        }
        int p = fight.phase;
        return BossTimers.of("skull", BossTimers.when(!boss.getCommandTags().contains(SPLIT_TAG), fight.skull), "volley", BossTimers.when(p == 3, fight.volley),
                "minion", BossTimers.when(p >= 2, fight.minion), "slam", BossTimers.when(p >= 2, fight.slam), "traps", BossTimers.when(p == 3, fight.trap));
    }

    public static boolean isWithered(Entity entity) {
        return entity.getCommandTags().contains(TAG);
    }

    // A skeleton he summoned or one of his skulls turned skeleton.
    public static boolean isHisSkeleton(Entity entity) {
        return entity.getCommandTags().contains(MINION_TAG) || entity.getCommandTags().contains(GUARD_TAG);
    }

    public static void register() {
        CoppercaDisplays.registerTag(WitheredSkulls.TAG);
        WitheredSummoning.register();
        BossSaves.save(StructureBosses.WITHERED, WitheredBoss::isHisSkeleton, boss -> { // mid vanish / phase shift his AI stays off
            Fight fight = boss.getAttached(FIGHT);
            if (fight != null && (fight.vanish > 0 || fight.shift > 0)) {
                boss.setAiDisabled(true);
            }
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> { // saved mid-vanish: hidden again (mobs don't save it), his gear is off
            if (isWithered(entity) && entity instanceof MobEntity boss && boss.getAttached(FIGHT) instanceof Fight fight && fight.vanish > 0) {
                boss.setInvisible(true);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (isWithered(entity) && entity.getWorld() instanceof ServerWorld world) {
                if (entity instanceof MobEntity boss && boss.getAttached(FIGHT) != null) {
                    WitheredSkulls.remove(world, boss.getAttached(FIGHT));
                }
                ExperienceOrbEntity.spawn(world, entity.getPos(), pointsToLevel(MathHelper.nextBetween(world.getRandom(), XP_MIN_LEVEL, XP_MAX_LEVEL)));
            }
        });
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> { // his summoned skeletons drop everything but skulls
            if (context.get(LootContextParameters.THIS_ENTITY) instanceof Entity entity && entity.getCommandTags().contains(MINION_TAG)) {
                drops.removeIf(stack -> stack.isOf(Items.WITHER_SKELETON_SKULL));
            }
        });
    }

    // XP points from level 0 to this level.
    static int pointsToLevel(int level) {
        int points = 0;
        for (int l = 0; l < level; l++) {
            points += l >= 30 ? 112 + (l - 30) * 9 : l >= 15 ? 37 + (l - 15) * 5 : 7 + l * 2;
        }
        return points;
    }

    public static void tickWorld(ServerWorld world) {
        WitheredSummoning.tickWorld(world);
        WitheredSlam.tickWorld(world);
        WitheredSpiral.tickWorld(world);
    }

    // Fight over (walked away): attacks start over, his traps close. Unloaded or dead: nothing (his fight stays saved on him).
    public static void end(ServerWorld world, @Nullable MobEntity boss) {
        Fight fight = boss == null ? null : boss.getAttached(FIGHT);
        if (fight != null && fight.vanish == 0) {
            fight.restart();
            fight.traps.clear();
        }
    }

    public static void clear() {
        WitheredSummoning.clear();
        WitheredSlam.clear();
        WitheredSpiral.clear();
    }

    // Every tick from StructureBosses.
    public static void tick(MobEntity boss, ServerWorld world, boolean engaged) {
        if (WitheredSummoning.isBuilding(boss)) {
            return;
        }
        Fight fight = fight(boss);
        WitheredSpiral.tickTraps(world, fight);
        if (fight.vanish > 0) {
            tickVanish(boss, world, fight);
            return;
        }
        if (fight.shift > 0) {
            WitheredPhaseShift.tick(boss, world, fight);
            return;
        }
        if (!boss.getCommandTags().contains(BUILT_TAG) || boss.isAiDisabled() || boss.isInvisible()) {
            finish(boss); // /summon'ed, or a restart cut his entrance / a vanish / a phase shift short
            fight.mining = false;
        }
        boolean split = boss.getCommandTags().contains(SPLIT_TAG);
        if (!split) {
            WitheredSkulls.hover(boss, world, fight);
        }
        ServerPlayerEntity target = engaged ? target(boss, world) : null;
        if (target == null) {
            return;
        }
        int phase = phase(boss);
        if (phase > fight.phase) {
            boolean first = fight.phase == 0; // a loaded or /summon'ed boss starts where his health is, without the show
            fight.phase = phase;
            if (!first) {
                WitheredPhaseShift.start(boss, world, fight);
                return;
            }
        }
        if (phase == 3 && !split) {
            WitheredSkulls.split(boss, world, fight, target);
            split = true;
        }
        if (!split && --fight.skull <= 0) {
            WitheredSkulls.shoot(boss, world, fight, target);
            fight.skull = SKULL_INTERVAL;
        }
        if (phase == 3 && --fight.volley <= 0) {
            WitheredSkulls.volley(boss, world, target);
            fight.volley = VOLLEY_INTERVAL;
        }
        if (phase >= 2 && --fight.minion <= 0) {
            summonMinion(boss, world, target);
            fight.minion = MINION_INTERVAL;
        }
        if (phase >= 2 && --fight.slam <= 0 && boss.squaredDistanceTo(target) <= SLAM_REACH * SLAM_REACH) { // waits until someone is in reach
            WitheredSlam.slam(boss, world);
            fight.slam = SLAM_INTERVAL;
        }
        if (phase == 3 && --fight.trap <= 0) {
            WitheredSpiral.openTraps(world, target, fight);
            fight.trap = TRAP_INTERVAL;
        }
        if (fight.mining) {
            fight.mining = WitheredMining.tick(boss, world, target);
        } else {
            checkStuck(boss, world, fight, target);
        }
    }

    public static int phase(MobEntity boss) {
        float health = boss.getHealth() / boss.getMaxHealth();
        return health > PHASE_TWO ? 1 : health > PHASE_THREE ? 2 : 3;
    }

    @Nullable
    private static ServerPlayerEntity target(MobEntity boss, ServerWorld world) {
        if (boss.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player)) {
            return player;
        }
        ServerPlayerEntity nearest = StructureBosses.nearestFighter(world, boss.getPos(), StructureBosses.FIGHT_RANGE);
        if (nearest != null) {
            boss.setTarget(nearest);
        }
        return nearest;
    }

    // Gear on (drop chance 0), visible, AI on.
    static void finish(MobEntity boss) {
        for (int i = 0; i < SLOTS.length; i++) {
            gear(boss, i);
        }
        boss.setCanPickUpLoot(false);
        boss.setInvisible(false);
        boss.setCustomNameVisible(true);
        boss.setAiDisabled(false);
        boss.setInvulnerable(false);
        boss.addCommandTag(BUILT_TAG);
    }

    static void gear(MobEntity mob, int piece) {
        mob.equipStack(SLOTS[piece], new ItemStack(GEAR[piece]));
        mob.setEquipmentDropChance(SLOTS[piece], 0);
    }

    @Nullable
    static WitherSkeletonEntity spawnSkeleton(ServerWorld world, Vec3d pos, String tag) {
        WitherSkeletonEntity mob = EntityType.WITHER_SKELETON.create(world, SpawnReason.MOB_SUMMONED);
        if (mob == null) {
            return null;
        }
        mob.refreshPositionAndAngles(pos.x, pos.y, pos.z, world.getRandom().nextFloat() * 360, 0);
        mob.initialize(world, world.getLocalDifficulty(BlockPos.ofFloored(pos)), SpawnReason.MOB_SUMMONED, null);
        mob.addCommandTag(tag);
        mob.setPersistent();
        world.spawnEntity(mob);
        return mob;
    }

    private static void summonMinion(MobEntity boss, ServerWorld world, ServerPlayerEntity target) {
        if (world.getEntitiesByClass(WitherSkeletonEntity.class, boss.getBoundingBox().expand(StructureBosses.FIGHT_RANGE),
                mob -> mob.getCommandTags().contains(MINION_TAG)).size() >= MAX_MINIONS) {
            return;
        }
        Vec3d spot = WitheredSummoning.spotNear(world, boss.getPos(), 2, 4);
        WitherSkeletonEntity minion = spot == null ? null : spawnSkeleton(world, spot, MINION_TAG);
        if (minion != null) {
            minion.setTarget(target);
            WitheredSpiral.burst(world, spot);
            CoppercaDisplays.playSound(world, spot, "entity.wither_skeleton.ambient", 1.5F, 0.7F);
        }
    }

    // No progress for 3s while his target is out of reach, or in lava: vanish, then come back next to the target.
    private static void checkStuck(MobEntity boss, ServerWorld world, Fight fight, ServerPlayerEntity target) {
        if (boss.age % STUCK_CHECK != 0) {
            return;
        }
        boolean noProgress = fight.lastPos != null && boss.getPos().distanceTo(fight.lastPos) < 1 && boss.distanceTo(target) > 3;
        fight.lastPos = boss.getPos();
        fight.stuck = boss.isInLava() ? STUCK_LIMIT : noProgress ? fight.stuck + STUCK_CHECK : 0;
        if (fight.stuck < STUCK_LIMIT) {
            return;
        }
        if (WitheredMining.inLowGap(world, target)) {
            fight.stuck = 0;
            fight.mining = true;
            WitheredMining.start(boss, world);
            return;
        }
        Vec3d destination = WitheredSummoning.spotNear(world, target.getPos(), 2, 4);
        if (destination == null) {
            return; // nowhere to stand by them (tried again next second)
        }
        WitheredSpiral.burst(world, boss.getPos());
        CoppercaDisplays.playSound(world, boss.getPos(), "entity.enderman.teleport", 1.5F, 0.5F);
        for (EquipmentSlot slot : SLOTS) {
            boss.equipStack(slot, ItemStack.EMPTY); // invisible mobs still show their gear
        }
        boss.setInvisible(true);
        boss.setCustomNameVisible(false);
        boss.setAiDisabled(true);
        boss.setInvulnerable(true);
        boss.requestTeleport(destination.x, destination.y, destination.z); // moved while hidden: the client's glide to the new spot isn't seen
        boss.fallDistance = 0;
        WitheredSkulls.remove(world, fight);
        fight.vanish = VANISH_TICKS;
        fight.destination = destination;
        fight.stuck = 0;
    }

    private static void tickVanish(MobEntity boss, ServerWorld world, Fight fight) {
        Vec3d destination = fight.destination;
        WitheredSpiral.draw(world, destination, VANISH_TICKS - fight.vanish, 1.3, 3);
        boss.setVelocity(Vec3d.ZERO);
        if (--fight.vanish > 0) {
            return;
        }
        finish(boss);
        fight.lastPos = null; // attack timers carry on
        CoppercaDisplays.particle(world, ParticleTypes.LARGE_SMOKE, destination.x, destination.y + 1.2, destination.z, 30, 0.4, 0.8, 0.4, 0.02);
        CoppercaDisplays.playSound(world, destination, "entity.wither_skeleton.ambient", 2F, 0.5F);
    }
}
