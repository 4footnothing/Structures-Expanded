package fourfootnothing.structuresexpanded.boss.golem;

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

import java.util.Optional;

// Golem (iron golem, tag "golem", villager compound). Stats + bar: StructureBosses; armour wear + projectile bounce: mixins.
// Enraged (= engaged) once a player hits him: bar shows, he chases up to 45 blocks and attacks until he dies or everyone leaves.
// Attacks: blast (10s), slam + dirt throw (20s, 10s below half), roses (4s, 2s below half), anvil drop (13s, above half only),
// iron ring beams (15s, below half only).
// Below half health he also moves twice as fast.
// His fight (timers and the attack under way) is kept on him (FIGHT), so it is saved with him (BossSaves).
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

    // Ticks until each attack (first ones staggered so they don't all fire together), and the anvil / iron ring / lifted dirt under way.
    static final class Fight {
        static final Codec<Fight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("blast").forGetter(fight -> fight.blast),
                Codec.INT.fieldOf("slam").forGetter(fight -> fight.slam),
                Codec.INT.fieldOf("rose").forGetter(fight -> fight.rose),
                Codec.INT.fieldOf("ring_timer").forGetter(fight -> fight.ringTimer),
                Codec.INT.fieldOf("anvil").forGetter(fight -> fight.anvil),
                GolemAnvil.Drop.CODEC.optionalFieldOf("drop").forGetter(fight -> Optional.ofNullable(fight.drop)),
                GolemIronRing.Ring.CODEC.optionalFieldOf("ring").forGetter(fight -> Optional.ofNullable(fight.ring)),
                GolemThrows.Held.CODEC.optionalFieldOf("held").forGetter(fight -> Optional.ofNullable(fight.held))
        ).apply(instance, (blast, slam, rose, ringTimer, anvil, drop, ring, held) -> {
            Fight fight = new Fight();
            fight.blast = blast;
            fight.slam = slam;
            fight.rose = rose;
            fight.ringTimer = ringTimer;
            fight.anvil = anvil;
            fight.drop = drop.orElse(null);
            fight.ring = ring.orElse(null);
            fight.held = held.orElse(null);
            return fight;
        }));

        int blast = BLAST_INTERVAL;
        int slam = 120;
        int rose = 60;
        int ringTimer = RING_FIRST;
        int anvil = ANVIL_INTERVAL;
        GolemAnvil.Drop drop;
        GolemIronRing.Ring ring;
        GolemThrows.Held held;
    }

    private static final AttachmentType<Fight> FIGHT = AttachmentRegistry.createPersistent(Structuresexpanded.id("golem_fight"), Fight.CODEC);

    public static void register() {
        GolemThrows.register();
        BossSaves.save(StructureBosses.GOLEM, entity -> false, golem -> { // goes on: his chase range (not saved) and anger again
            if (golem instanceof IronGolemEntity iron && golem.getWorld() instanceof ServerWorld world) {
                rageRange(iron, true);
                keepAngry(iron, world);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof IronGolemEntity golem && isGolem(golem) && golem.getWorld() instanceof ServerWorld world) {
                stopAttacks(golem, world); // his anvil / ring / dirt don't hang on
            }
        });
    }

    // Debug overlay: his attacks (anvil before half health, iron ring after).
    public static String timers(MobEntity golem) {
        Fight fight = golem.getAttached(FIGHT);
        if (fight == null) {
            return "";
        }
        boolean half = StructureBosses.isHalfHealth(golem);
        return BossTimers.of("blast", fight.blast, "slam", fight.slam, "roses", fight.rose, "anvil", BossTimers.when(!half, fight.anvil), "iron ring", BossTimers.when(half, fight.ringTimer));
    }

    public static boolean isGolem(Entity entity) {
        return entity instanceof IronGolemEntity && entity.getCommandTags().contains(TAG);
    }

    public static void onEngage(IronGolemEntity golem, ServerPlayerEntity player) {
        rageRange(golem, true);
        angerAt(golem, player);
    }

    // Fight over (golem null: unloaded or dead; an unloaded one keeps his fight saved).
    public static void end(ServerWorld world, @Nullable IronGolemEntity golem) {
        if (golem != null) {
            stopAttacks(golem, world);
            rageRange(golem, false);
            golem.stopAnger(); // calm down, bar hides
        }
    }

    private static void stopAttacks(IronGolemEntity golem, ServerWorld world) {
        Fight fight = golem.getAttached(FIGHT);
        if (fight != null) {
            GolemThrows.cancel(world, fight);
            GolemIronRing.stop(world, fight);
            GolemAnvil.stop(world, fight);
            golem.removeAttached(FIGHT);
        }
    }

    // Every tick from StructureBosses.
    public static void tick(IronGolemEntity golem, ServerWorld world, boolean engaged, int ticks) {
        if (ticks % 10 == 0) {
            frenzy(golem);
        }
        Fight fight = golem.getAttached(FIGHT);
        if (fight != null) {
            GolemThrows.tickHeld(golem, world, fight);
            GolemIronRing.tick(golem, world, fight);
            GolemAnvil.tick(golem, world, fight);
        }
        if (!engaged) {
            return;
        }
        if (ticks % 10 == 0) {
            keepAngry(golem, world);
        }
        if (fight == null) {
            fight = new Fight();
            golem.setAttached(FIGHT, fight);
        }
        boolean half = StructureBosses.isHalfHealth(golem);
        fight.slam = Math.min(fight.slam, half ? SLAM_INTERVAL_HALF : SLAM_INTERVAL);
        fight.rose = Math.min(fight.rose, half ? ROSE_INTERVAL_HALF : ROSE_INTERVAL);
        if (--fight.blast <= 0) {
            GolemBlast.blast(golem, world);
            fight.blast = BLAST_INTERVAL;
        }
        if (--fight.slam <= 0) {
            GolemThrows.slam(golem, world, fight);
            fight.slam = half ? SLAM_INTERVAL_HALF : SLAM_INTERVAL;
        }
        if (--fight.rose <= 0) {
            GolemThrows.roses(golem, world);
            fight.rose = half ? ROSE_INTERVAL_HALF : ROSE_INTERVAL;
        }
        if (!half && --fight.anvil <= 0) {
            GolemAnvil.start(golem, world, fight);
            fight.anvil = ANVIL_INTERVAL;
        }
        if (half && --fight.ringTimer <= 0) {
            GolemIronRing.start(golem, world, fight);
            fight.ringTimer = RING_INTERVAL;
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

    // While enraged he follows players up to 45 blocks (not saved: set again as a saved fight goes on).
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
