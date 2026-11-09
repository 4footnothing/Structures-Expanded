package fourfootnothing.structuresexpanded.boss.golem;

import fourfootnothing.structuresexpanded.boss.BossTimers;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Golem (iron golem, tag "golem", villager compound). Stats + bar: StructureBosses; armour wear + projectile bounce: mixins.
// Enraged (= engaged) once a player hits him: bar shows, he chases up to 45 blocks and attacks until he dies or everyone leaves.
// Attacks: blast (10s), slam + dirt throw (20s, 10s below half), roses (4s, 2s below half), anvil drop (13s, above half only),
// iron ring beams (15s, below half only).
// Below half health he also moves twice as fast.
public class GolemBoss {

    public static final String TAG = "golem";
    public static final float ARMOUR_WEAR = 3;   // armour durability lost to his hits
    private static final int ANGER_TICKS = 600;  // topped up while enraged
    private static final double FRENZY_SPEED = 1; // +100% speed below half health
    private static final Identifier RAGE_RANGE_ID = Structuresexpanded.id("golem_rage_range"); // keeps chasing past vanilla's 16 blocks
    private static final Identifier FRENZY_ID = Structuresexpanded.id("golem_frenzy");

    private static final int BLAST_INTERVAL = 200;
    private static final int SLAM_INTERVAL = 400, SLAM_INTERVAL_HALF = 200;
    private static final int ROSE_INTERVAL = 80, ROSE_INTERVAL_HALF = 40;
    private static final int RING_INTERVAL = 300, RING_FIRST = 40;
    private static final int ANVIL_INTERVAL = 260;

    // Ticks until each attack (first ones staggered so they don't all fire together).
    private static final class Fight {
        int blast = BLAST_INTERVAL;
        int slam = 120;
        int rose = 60;
        int ring = RING_FIRST;
        int anvil = ANVIL_INTERVAL;
    }

    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();

    // Debug overlay: his attacks (anvil before half health, iron ring after).
    public static String timers(MobEntity golem) {
        Fight fight = FIGHTS.get(golem.getUuid());
        if (fight == null) {
            return "";
        }
        boolean half = StructureBosses.isHalfHealth(golem);
        return BossTimers.of("blast", fight.blast, "slam", fight.slam, "roses", fight.rose, "anvil", BossTimers.when(!half, fight.anvil), "iron ring", BossTimers.when(half, fight.ring));
    }

    public static boolean isGolem(Entity entity) {
        return entity instanceof IronGolemEntity && entity.getCommandTags().contains(TAG);
    }

    public static void clear() {
        FIGHTS.clear();
        GolemThrows.clear();
        GolemIronRing.clear();
        GolemAnvil.clear();
    }

    public static void onEngage(IronGolemEntity golem, ServerPlayerEntity player) {
        rageRange(golem, true);
        angerAt(golem, player);
    }

    // Fight over or golem gone (golem null if unloaded/dead).
    public static void end(UUID id, ServerWorld world, @Nullable IronGolemEntity golem) {
        FIGHTS.remove(id);
        GolemThrows.cancel(id, world);
        GolemIronRing.stop(id, world);
        GolemAnvil.stop(id, world);
        if (golem != null) {
            rageRange(golem, false);
            golem.stopAnger(); // calm down, bar hides
        }
    }

    // Every tick from StructureBosses.
    public static void tick(IronGolemEntity golem, ServerWorld world, boolean engaged, int ticks) {
        if (ticks % 10 == 0) {
            frenzy(golem);
        }
        GolemThrows.tickHeld(golem, world);
        GolemIronRing.tick(golem, world);
        GolemAnvil.tick(golem, world);
        if (!engaged) {
            return;
        }
        if (ticks % 10 == 0) {
            keepAngry(golem, world);
        }
        Fight fight = FIGHTS.computeIfAbsent(golem.getUuid(), id -> new Fight());
        boolean half = StructureBosses.isHalfHealth(golem);
        fight.slam = Math.min(fight.slam, half ? SLAM_INTERVAL_HALF : SLAM_INTERVAL);
        fight.rose = Math.min(fight.rose, half ? ROSE_INTERVAL_HALF : ROSE_INTERVAL);
        if (--fight.blast <= 0) {
            GolemBlast.blast(golem, world);
            fight.blast = BLAST_INTERVAL;
        }
        if (--fight.slam <= 0) {
            GolemThrows.slam(golem, world);
            fight.slam = half ? SLAM_INTERVAL_HALF : SLAM_INTERVAL;
        }
        if (--fight.rose <= 0) {
            GolemThrows.roses(golem, world);
            fight.rose = half ? ROSE_INTERVAL_HALF : ROSE_INTERVAL;
        }
        if (!half && --fight.anvil <= 0) {
            GolemAnvil.start(golem, world);
            fight.anvil = ANVIL_INTERVAL;
        }
        if (half && --fight.ring <= 0) {
            GolemIronRing.start(golem, world);
            fight.ring = RING_INTERVAL;
        }
    }

    // Stays angry at his current target (or the nearest player) while the fight lasts.
    private static void keepAngry(IronGolemEntity golem, ServerWorld world) {
        ServerPlayerEntity target = golem.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player)
                && player.squaredDistanceTo(golem) <= StructureBosses.FIGHT_RANGE * StructureBosses.FIGHT_RANGE
                ? player : StructureBosses.nearestFighter(world, golem.getPos(), StructureBosses.FIGHT_RANGE);
        if (target != null) {
            angerAt(golem, target);
        }
    }

    private static void angerAt(IronGolemEntity golem, ServerPlayerEntity player) {
        golem.setAngryAt(player.getUuid());
        golem.setAngerTime(ANGER_TICKS);
        if (golem.getTarget() != player) {
            golem.setTarget(player);
        }
    }

    // Twice as fast below half health.
    private static void frenzy(IronGolemEntity golem) {
        EntityAttributeInstance speed = golem.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        boolean half = StructureBosses.isHalfHealth(golem);
        if (half && !speed.hasModifier(FRENZY_ID)) {
            speed.addTemporaryModifier(new EntityAttributeModifier(FRENZY_ID, FRENZY_SPEED, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else if (!half) {
            speed.removeModifier(FRENZY_ID);
        }
    }

    // While enraged he follows players up to 45 blocks (not saved: the fight state isn't either).
    private static void rageRange(IronGolemEntity golem, boolean enraged) {
        EntityAttributeInstance range = golem.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
        if (range == null) {
            return;
        }
        range.removeModifier(RAGE_RANGE_ID);
        if (enraged && range.getBaseValue() < StructureBosses.FIGHT_RANGE) {
            range.addTemporaryModifier(new EntityAttributeModifier(RAGE_RANGE_ID, StructureBosses.FIGHT_RANGE - range.getBaseValue(), EntityAttributeModifier.Operation.ADD_VALUE));
        }
    }
}
