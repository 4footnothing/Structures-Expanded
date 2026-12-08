package fourfootnothing.structuresexpanded.boss;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.motherspider.MotherSpiderBoss;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

// Saved fights: a boss's fight state lives in data attachments on the boss (each boss its own, MotherSpiderBoss.FIGHT), written with the entity
// (quitting, a server stop, its chunk unloading) and read back with it. FIGHTERS: the players in the fight, there while it is on. A fight whose
// players all left the game, or one just loaded, is paused: the boss and its minions frozen (no AI, PAUSED_TAG), its timers and attacks stopped,
// until a fighter is in range again. Walking away still ends a fight. Bosses in MINIONS only (the others still start over).
public final class BossSaves {

    private static final AttachmentType<List<UUID>> FIGHTERS = AttachmentRegistry.createPersistent(Structuresexpanded.id("boss_fighters"), Uuids.INT_STREAM_CODEC.listOf());
    private static final String PAUSED_TAG = "boss_paused";
    // the bosses whose fights are saved, and which mobs are their minions (frozen with them)
    private static final Map<StructureBosses.Spec, Predicate<Entity>> MINIONS = Map.of(
            StructureBosses.MOTHER_SPIDER, entity -> entity.getCommandTags().contains(MotherSpiderBoss.SPIDERLING_TAG));
    private static final Set<UUID> PAUSED = new HashSet<>();

    private BossSaves() {
    }

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof MobEntity boss && boss.hasAttached(FIGHTERS) && entity.getWorld() instanceof ServerWorld world) {
                ended(boss, world); // killed while paused (/kill): its frozen minions move again
            }
        });
    }

    static boolean saves(StructureBosses.Spec spec) {
        return MINIONS.containsKey(spec);
    }

    static boolean isPaused(Entity boss) {
        return PAUSED.contains(boss.getUuid());
    }

    // Loaded: in a fight when it was saved (it waits, paused, for its players).
    static boolean loaded(MobEntity boss) {
        if (!boss.hasAttached(FIGHTERS)) {
            return false;
        }
        PAUSED.add(boss.getUuid());
        boss.setAiDisabled(true);
        return true;
    }

    static void started(MobEntity boss, ServerPlayerEntity player) {
        boss.setAttached(FIGHTERS, List.of(player.getUuid()));
    }

    // A fighter is in range: who is in the fight now; a paused fight goes on.
    static void inRange(MobEntity boss, ServerWorld world, List<ServerPlayerEntity> fighters) {
        boss.setAttached(FIGHTERS, fighters.stream().map(Entity::getUuid).toList());
        if (PAUSED.remove(boss.getUuid())) {
            boss.setAiDisabled(false);
            for (Entity minion : world.getOtherEntities(boss, boss.getBoundingBox().expand(StructureBosses.FIGHT_RANGE), entity -> entity.getCommandTags().contains(PAUSED_TAG))) {
                minion.removeCommandTag(PAUSED_TAG);
                if (minion instanceof MobEntity mob) {
                    mob.setAiDisabled(false);
                    if (mob.getTarget() == null) {
                        mob.setTarget(StructureBosses.nearestFighter(world, mob.getPos(), StructureBosses.FIGHT_RANGE));
                    }
                }
            }
        }
    }

    // Nobody in range: true (and paused) if one of its fighters left the game; false: they walked away, the fight ends.
    static boolean pauseIfLeft(MobEntity boss, ServerWorld world, MinecraftServer server) {
        if (PAUSED.contains(boss.getUuid())) {
            return true;
        }
        List<UUID> fighters = boss.getAttached(FIGHTERS);
        if (fighters == null || fighters.stream().allMatch(id -> server.getPlayerManager().getPlayer(id) != null)) {
            return false;
        }
        PAUSED.add(boss.getUuid());
        boss.setAiDisabled(true);
        Predicate<Entity> minion = MINIONS.get(StructureBosses.spec(boss));
        for (Entity entity : world.getOtherEntities(boss, boss.getBoundingBox().expand(StructureBosses.FIGHT_RANGE), minion)) {
            if (entity instanceof MobEntity mob && !mob.isAiDisabled()) {
                mob.setAiDisabled(true);
                mob.addCommandTag(PAUSED_TAG);
            }
        }
        return true;
    }

    // Fight over (walked away, or the boss died): nothing saved any more, its minions free.
    static void ended(MobEntity boss, ServerWorld world) {
        boss.removeAttached(FIGHTERS);
        if (PAUSED.contains(boss.getUuid())) {
            inRange(boss, world, List.of());
            boss.removeAttached(FIGHTERS);
        }
    }

    // Unloaded or died: its saved state goes with it.
    static void forget(UUID id) {
        PAUSED.remove(id);
    }

    static void clear() {
        PAUSED.clear();
    }
}
