package fourfootnothing.structuresexpanded.boss.copperca;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.SavedList;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// Copperca's saved fight: what his fight has under way is written on him whenever he is saved (read off the fight's own maps as it is
// written) and put back as he loads, paused (him and his minions frozen, BossSaves.hold) until one of his players is near again. His sky
// rods, crushes and shards are world lists (SavedList), the guards' blocks saved throws. Players who walked away still reset him; a fight
// whose players left the game waits for them.
public final class CoppercaSave {

    private static final double WATCH_RANGE = 45.0;
    private static final int UNWATCHED_RESET_TICKS = 100;
    private static final double MINION_RANGE = 64.0;

    // ints: sky drop timer, crush timer, engaged, his own NoAI (under the pause's).
    private record Snapshot(List<Integer> ints, Set<UUID> fighters, CoppercaOrbitEvents.Saved orbit, CoppercaLeash.Saved leash,
                            Optional<CoppercaRodRing.Ring> ring, Optional<CoppercaTrials.Trial> trial, Optional<CoppercaMinions.Summoner> summoner,
                            Optional<CoppercaGuards.Group> guards, Optional<CoppercaRooftop.Saved> rooftop) {
        static final Codec<Snapshot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.listOf().fieldOf("ints").forGetter(Snapshot::ints),
                SavedList.UUIDS.fieldOf("fighters").forGetter(Snapshot::fighters),
                CoppercaOrbitEvents.Saved.CODEC.fieldOf("orbit").forGetter(Snapshot::orbit),
                CoppercaLeash.Saved.CODEC.fieldOf("leash").forGetter(Snapshot::leash),
                CoppercaRodRing.Ring.CODEC.optionalFieldOf("ring").forGetter(Snapshot::ring),
                CoppercaTrials.Trial.CODEC.optionalFieldOf("trial").forGetter(Snapshot::trial),
                CoppercaMinions.Summoner.CODEC.optionalFieldOf("summoner").forGetter(Snapshot::summoner),
                CoppercaGuards.Group.CODEC.optionalFieldOf("guards").forGetter(Snapshot::guards),
                CoppercaRooftop.Saved.CODEC.optionalFieldOf("rooftop").forGetter(Snapshot::rooftop)
        ).apply(instance, Snapshot::new));
    }

    // On him while his fight is on: written from the live fight, or as it was read until it is put back (a save before his first tick).
    private record Holder(@Nullable LivingEntity copperca, @Nullable Snapshot loaded) {
    }

    private static final AttachmentType<Holder> FIGHT = AttachmentRegistry.createPersistent(Structuresexpanded.id("copperca_fight"),
            Snapshot.CODEC.xmap(snapshot -> new Holder(null, snapshot), holder -> holder.loaded() != null ? holder.loaded() : snapshot(holder.copperca())));

    private static final Map<UUID, Boolean> PAUSED = new HashMap<>();      // Copperca -> his own NoAI under the pause's
    private static final Map<UUID, Set<UUID>> FIGHTERS = new HashMap<>();  // players near him, and those who left the game there
    private static final Map<UUID, Long> WATCHED = new HashMap<>();        // world time a player was last near him
    private static final Map<UUID, ServerWorld> LOADED = new HashMap<>();  // Coppercas with a fight in memory

    private CoppercaSave() {
    }

    static void register() {
        CoppercaSkyDrops.register();
        CoppercaCrush.register();
        CoppercaShards.register();
    }

    private static Snapshot snapshot(LivingEntity copperca) {
        UUID id = copperca.getUuid();
        Boolean noAi = PAUSED.get(id);
        return new Snapshot(List.of(CoppercaSkyDrops.timer(id), CoppercaCrush.timer(id), CoppercaMusic.isEngaged(id) ? 1 : 0,
                (noAi != null ? noAi : ((MobEntity) copperca).isAiDisabled()) ? 1 : 0),
                FIGHTERS.getOrDefault(id, Set.of()), CoppercaOrbitEvents.save(id), CoppercaLeash.save(id), CoppercaRodRing.save(id), CoppercaTrials.save(id),
                CoppercaMinions.save(id), CoppercaGuards.save(id), CoppercaRooftop.save(id));
    }

    // Loaded mid-trial while hidden: he stays hidden (CoppercaHiddenGear), the trial goes on.
    static boolean hidden(LivingEntity copperca) {
        Holder holder = copperca.getAttached(FIGHT);
        return holder != null && holder.loaded() != null && holder.loaded().trial().map(trial -> trial.hidden).orElse(false);
    }

    // Every tick for a living Copperca, before his fight: true while it waits (paused) or was just reset.
    static boolean tick(ServerWorld world, SkeletonEntity copperca) {
        UUID id = copperca.getUuid();
        LOADED.put(id, world);
        Holder holder = copperca.getAttached(FIGHT);
        if (holder != null && holder.loaded() != null) {
            restore(world, copperca, holder.loaded());
        }
        List<ServerPlayerEntity> near = world.getPlayers(player -> !player.isSpectator() && !player.isCreative() // creative ones neither go on with nor hold his fight
                && player.squaredDistanceTo(copperca) <= WATCH_RANGE * WATCH_RANGE);
        PlayerManager players = world.getServer().getPlayerManager();
        Set<UUID> fighters = FIGHTERS.computeIfAbsent(id, key -> new HashSet<>());
        fighters.removeIf(player -> !near.isEmpty() || players.getPlayer(player) != null); // someone near: just them (one who left for good can't hold it forever)
        near.forEach(player -> fighters.add(player.getUuid()));
        boolean someoneLeft = fighters.size() > near.size();
        boolean progress = CoppercaOrbitEvents.hasFightProgress(copperca);
        boolean fight = progress || CoppercaMusic.isEngaged(id);
        if (PAUSED.containsKey(id)) {
            if (near.isEmpty() && someoneLeft) {
                freezeMinions(world, copperca, true); // again: his minions may load after him
                return true;
            }
            resume(world, copperca);
            if (near.isEmpty()) { // his players are in the game but walked away
                CoppercaOrbitEvents.resetFight(world, copperca);
                return true;
            }
        }
        long now = world.getTime();
        Long last = WATCHED.get(id);
        boolean away = last == null || now - last > UNWATCHED_RESET_TICKS; // no save, just loaded: a fight a restart cut short resets
        if (!near.isEmpty()) {
            WATCHED.put(id, now);
        } else if (someoneLeft && fight) {
            pause(world, copperca);
            return true;
        }
        if (away && progress) {
            CoppercaOrbitEvents.resetFight(world, copperca);
            return true;
        }
        if (!fight) {
            copperca.removeAttached(FIGHT);
            fighters.clear();
        } else if (!copperca.hasAttached(FIGHT)) {
            copperca.setAttached(FIGHT, new Holder(copperca, null));
        } else if (now % 20 == 0) {
            freezeMinions(world, copperca, false); // minions that loaded after it went on
        }
        return false;
    }

    // Read from a save: his fight goes back in, its displays and orbs made again, paused until his players are back.
    private static void restore(ServerWorld world, SkeletonEntity copperca, Snapshot snapshot) {
        UUID id = copperca.getUuid();
        CoppercaOrbitEvents.forget(world, id);
        CoppercaOrbitEvents.load(world, copperca, snapshot.orbit());
        CoppercaLeash.load(id, snapshot.leash());
        snapshot.ring().ifPresent(ring -> CoppercaRodRing.load(world, copperca, ring));
        snapshot.trial().ifPresent(trial -> CoppercaTrials.load(world, id, trial));
        snapshot.summoner().ifPresent(summoner -> CoppercaMinions.load(id, summoner));
        snapshot.guards().ifPresent(group -> CoppercaGuards.load(world, id, group));
        snapshot.rooftop().ifPresent(rooftop -> CoppercaRooftop.load(world, copperca, rooftop));
        CoppercaSkyDrops.load(id, snapshot.ints().get(0));
        CoppercaCrush.load(id, snapshot.ints().get(1));
        if (snapshot.ints().get(2) == 1) {
            CoppercaMusic.engage(world, copperca);
        }
        FIGHTERS.put(id, new HashSet<>(snapshot.fighters()));
        copperca.setAttached(FIGHT, new Holder(copperca, null));
        copperca.setAiDisabled(snapshot.ints().get(3) == 1);
        pause(world, copperca);
    }

    // His players left the game (or he was just loaded): he and his minions stand frozen, his attacks wait, he can't be hurt.
    private static void pause(ServerWorld world, MobEntity copperca) {
        PAUSED.put(copperca.getUuid(), copperca.isAiDisabled());
        BossSaves.hold(copperca.getUuid(), true);
        copperca.setAiDisabled(true);
        copperca.setVelocity(Vec3d.ZERO);
        freezeMinions(world, copperca, true);
    }

    private static void resume(ServerWorld world, MobEntity copperca) {
        Boolean noAi = PAUSED.remove(copperca.getUuid());
        BossSaves.hold(copperca.getUuid(), false);
        copperca.setAiDisabled(noAi != null && noAi);
        freezeMinions(world, copperca, false);
        WATCHED.put(copperca.getUuid(), world.getTime());
    }

    private static void freezeMinions(ServerWorld world, Entity copperca, boolean frozen) {
        for (SkeletonEntity minion : world.getEntitiesByClass(SkeletonEntity.class, copperca.getBoundingBox().expand(MINION_RANGE),
                skeleton -> skeleton.getCommandTags().contains(CoppercaMinions.MINION_TAG) && skeleton.getCommandTags().contains(BossSaves.PAUSED_TAG) != frozen)) {
            minion.setAiDisabled(frozen);
            if (frozen) {
                minion.addCommandTag(BossSaves.PAUSED_TAG);
            } else {
                minion.removeCommandTag(BossSaves.PAUSED_TAG);
            }
        }
    }

    // His fight ended (reset or death): nothing saved any more.
    static void ended(ServerWorld world, LivingEntity copperca) {
        UUID id = copperca.getUuid();
        if (PAUSED.remove(id) != null) {
            BossSaves.hold(id, false);
            freezeMinions(world, copperca, false);
        }
        FIGHTERS.remove(id);
        LOADED.remove(id);
        copperca.removeAttached(FIGHT);
    }

    // Every tick per world: Coppercas that unloaded keep their fight saved on them; nothing of it stays here.
    static void tickWorld(ServerWorld world) {
        LOADED.entrySet().removeIf(entry -> {
            if (entry.getValue() != world || world.getEntity(entry.getKey()) != null) {
                return false;
            }
            UUID id = entry.getKey();
            CoppercaOrbitEvents.forget(world, id);
            PAUSED.remove(id);
            BossSaves.hold(id, false);
            FIGHTERS.remove(id);
            WATCHED.remove(id);
            return true;
        });
    }

    static void clearAll() {
        PAUSED.clear();
        FIGHTERS.clear();
        WATCHED.clear();
        LOADED.clear();
    }
}
