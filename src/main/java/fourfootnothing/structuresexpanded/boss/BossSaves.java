package fourfootnothing.structuresexpanded.boss;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

// Saved fights: a boss's fight state lives in data attachments on the boss (each boss its own, e.g. MotherSpiderBoss.FIGHT), its in-flight
// throws in one on the world (BossProjectiles), written with them (quitting, a server stop, a chunk unloading) and read back with them.
// FIGHTERS: the players in the fight, there while it is on. A fight whose players all left the game, or one just loaded, is paused: the boss
// and its minions frozen (no AI, PAUSED_TAG), its timers and attacks stopped, until a fighter is in range again. Walking away still ends a
// fight. Each saved boss registers itself (save()): its minions, and what to set up again when it goes on (unsaved modifiers, anger).
public final class BossSaves {

    private static final AttachmentType<List<UUID>> FIGHTERS = AttachmentRegistry.createPersistent(Structuresexpanded.id("boss_fighters"), Uuids.INT_STREAM_CODEC.listOf());
    public static final String PAUSED_TAG = "boss_paused";

    private record Saved(Predicate<Entity> minions, Consumer<MobEntity> resumed) {
    }

    private static final Map<String, Saved> SAVED = new HashMap<>(); // by boss tag
    private static final Set<UUID> PAUSED = new HashSet<>();
    private static final Set<UUID> HELD = new HashSet<>(); // paused fights of bosses that run their own (Pupil, Illusioner, Copperca)

    private BossSaves() {
    }

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof MobEntity boss && boss.hasAttached(FIGHTERS) && entity.getWorld() instanceof ServerWorld world) {
                ended(boss, world); // killed while paused (/kill): its frozen minions move again
            }
        });
    }

    // A boss whose fight is saved: which mobs are its minions (frozen with it), and what to do as its fight goes on after a pause.
    public static void save(StructureBosses.Spec spec, Predicate<Entity> minions, Consumer<MobEntity> resumed) {
        SAVED.put(spec.tag(), new Saved(minions, resumed));
    }

    static boolean saves(StructureBosses.Spec spec) {
        return SAVED.containsKey(spec.tag());
    }

    static boolean isPaused(Entity boss) {
        return PAUSED.contains(boss.getUuid());
    }

    public static boolean isPaused(@Nullable UUID boss) {
        return boss != null && (PAUSED.contains(boss) || HELD.contains(boss));
    }

    // A boss running its own fight pauses or goes on: its throws (BossProjectiles) and saved attacks (SavedList) wait meanwhile.
    public static void hold(UUID boss, boolean held) {
        if (held) {
            HELD.add(boss);
        } else {
            HELD.remove(boss);
        }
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
        boolean resumed = PAUSED.remove(boss.getUuid());
        if (resumed) {
            boss.setAiDisabled(false);
        }
        if (resumed || world.getTime() % 20 == 0) { // also minions loaded after it went on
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
        if (resumed) {
            Saved saved = SAVED.get(StructureBosses.spec(boss) == null ? "" : StructureBosses.spec(boss).tag());
            if (saved != null && boss.isAlive()) {
                saved.resumed().accept(boss);
            }
        }
    }

    // Nobody in range: true (and paused) if one of its fighters left the game; false: they walked away, the fight ends.
    static boolean pauseIfLeft(MobEntity boss, ServerWorld world, MinecraftServer server) {
        if (!PAUSED.contains(boss.getUuid())) {
            List<UUID> fighters = boss.getAttached(FIGHTERS);
            if (fighters == null || fighters.stream().allMatch(id -> server.getPlayerManager().getPlayer(id) != null)) {
                return false;
            }
            PAUSED.add(boss.getUuid());
            boss.setAiDisabled(true);
        }
        Saved saved = SAVED.get(StructureBosses.spec(boss).tag()); // again while paused: minions loaded after the boss
        for (Entity entity : world.getOtherEntities(boss, boss.getBoundingBox().expand(StructureBosses.FIGHT_RANGE), saved.minions())) {
            if (entity instanceof MobEntity mob && !mob.isAiDisabled()) {
                mob.setAiDisabled(true);
                mob.addCommandTag(PAUSED_TAG);
            }
        }
        return true;
    }

    // Fight over (walked away, or the boss died): nothing saved any more, its minions free.
    static void ended(MobEntity boss, ServerWorld world) {
        if (PAUSED.contains(boss.getUuid())) {
            inRange(boss, world, List.of());
        }
        boss.removeAttached(FIGHTERS);
    }

    // Unloaded or died: its saved state goes with it.
    static void forget(UUID id) {
        PAUSED.remove(id);
    }

    static void clear() {
        PAUSED.clear();
        HELD.clear();
    }
}
