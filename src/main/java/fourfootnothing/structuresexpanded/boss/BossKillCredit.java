package fourfootnothing.structuresexpanded.boss;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.Map;

// Boss kill advancements (Copper Clean-up, Camp Cleared, Four Little Piggies, Class Dismissed, Air Superiority, Bad Trade) count for everyone in the fight (non-spectators within 45 blocks), not just whoever landed the last hit.
// Otherwise a group splitting the four piglins (or the camp pair) between players could never get them.
public class BossKillCredit {

    // boss tag -> advancement; each criterion is named after the tag
    private static final Map<String, String> KILLS = Map.of(
            CoppercaOrbitEvents.COPPERCA_TAG, "copper_temple/killed_copperca",
            IllagerCampBosses.ALEXNOSEDER_TAG, "outpost/kill_vindicator_illager_camp",
            IllagerCampBosses.RAVERPHALAS_TAG, "outpost/kill_vindicator_illager_camp",
            NetherCageBosses.PORKY_TAG, "outpost/kill_piglin_nether_cage",
            NetherCageBosses.PIGGY_TAG, "outpost/kill_piglin_nether_cage",
            NetherCageBosses.PIGSPEARE_TAG, "outpost/kill_piglin_nether_cage",
            NetherCageBosses.PIGTICUS_TAG, "outpost/kill_piglin_nether_cage",
            PupilBoss.TAG, "tower/class_dismissed",
            IllagossaBoss.TAG, "scout/air_superiority",
            LancasterBoss.TAG, "sky/bad_trade");

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity.getWorld() instanceof ServerWorld world)) {
                return;
            }
            for (String tag : entity.getCommandTags()) {
                String advancement = KILLS.get(tag);
                if (advancement == null) {
                    continue;
                }
                String criterion = tag.equals(CoppercaOrbitEvents.COPPERCA_TAG) ? "kill" : tag;
                for (ServerPlayerEntity player : world.getPlayers(player -> !player.isSpectator()
                        && player.squaredDistanceTo(entity) <= StructureBosses.FIGHT_RANGE * StructureBosses.FIGHT_RANGE)) {
                    ScoutParties.grant(player, advancement, criterion);
                }
            }
        });
    }
}
