package fourfootnothing.structuresexpanded.boss.withered;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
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

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// The Withered (wither skeleton, tag the_withered): rises in a nether fortress after 50 wither skeleton kills there (WitheredSummoning).
// Full netherite, 200 HP, structure-boss immunities + no projectile damage (StructureBosses), Smite does nothing (data/minecraft/enchantment/smite.json).
// Above 50%: two hovering skulls shoot wither skulls every 5s (WitheredSkulls). 50-25%: + a wither skeleton every 10s (max 3, no skull drops)
// and a ground slam every 12s (WitheredSlam). Below 25%: the skulls become two netherite skeletons, he fires 3 skulls at once every 10s
// and spiral traps open near his target every 8s (WitheredSpiral). Stuck 3s (or in lava): vanishes and comes back out of a spiral next to his target.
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

    static final class Fight {
        @Nullable UUID[] skulls; // the two hovering skull displays
        int skull, volley, minion, slam, trap, stuck, vanish;
        @Nullable Vec3d lastPos, destination;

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

    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();

    public static boolean isWithered(Entity entity) {
        return entity.getCommandTags().contains(TAG);
    }

    public static void register() {
        CoppercaDisplays.registerTag(WitheredSkulls.TAG);
        WitheredSummoning.register();
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (isWithered(entity) && entity.getWorld() instanceof ServerWorld world) {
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

    // Fight over (gone: died or unloaded, so his skulls go too).
    public static void end(UUID id, ServerWorld world, boolean gone) {
        Fight fight = FIGHTS.get(id);
        if (fight == null) {
            return;
        }
        if (gone) {
            WitheredSkulls.remove(world, fight);
            FIGHTS.remove(id);
        } else if (fight.vanish == 0) {
            fight.restart();
        }
    }

    public static void clear() {
        FIGHTS.clear();
        WitheredSummoning.clear();
        WitheredSlam.clear();
        WitheredSpiral.clear();
    }

    // Every tick from StructureBosses.
    public static void tick(MobEntity boss, ServerWorld world, boolean engaged) {
        if (WitheredSummoning.isBuilding(boss)) {
            return;
        }
        Fight fight = FIGHTS.computeIfAbsent(boss.getUuid(), id -> new Fight());
        if (fight.vanish > 0) {
            tickVanish(boss, world, fight);
            return;
        }
        if (!boss.getCommandTags().contains(BUILT_TAG) || boss.isAiDisabled() || boss.isInvisible()) {
            finish(boss); // /summon'ed, or a restart cut his entrance / a vanish short
        }
        boolean split = boss.getCommandTags().contains(SPLIT_TAG);
        if (!split) {
            WitheredSkulls.hover(boss, world, fight);
        }
        ServerPlayerEntity target = engaged ? target(boss, world) : null;
        if (target == null) {
            return;
        }
        float health = boss.getHealth() / boss.getMaxHealth();
        int phase = health > 0.5F ? 1 : health > 0.25F ? 2 : 3;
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
            WitheredSpiral.openTraps(world, target);
            fight.trap = TRAP_INTERVAL;
        }
        checkStuck(boss, world, fight, target);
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
        boss.setAiDisabled(true);
        boss.setInvulnerable(true);
        WitheredSkulls.remove(world, fight);
        fight.vanish = VANISH_TICKS;
        fight.destination = destination;
    }

    private static void tickVanish(MobEntity boss, ServerWorld world, Fight fight) {
        Vec3d destination = fight.destination;
        WitheredSpiral.draw(world, destination, VANISH_TICKS - fight.vanish, 1.3, 3);
        boss.setVelocity(Vec3d.ZERO);
        if (--fight.vanish > 0) {
            return;
        }
        boss.requestTeleport(destination.x, destination.y, destination.z);
        boss.fallDistance = 0;
        finish(boss);
        fight.restart();
        CoppercaDisplays.particle(world, ParticleTypes.LARGE_SMOKE, destination.x, destination.y + 1.2, destination.z, 30, 0.4, 0.8, 0.4, 0.02);
        CoppercaDisplays.playSound(world, destination, "entity.wither_skeleton.ambient", 2F, 0.5F);
    }
}
