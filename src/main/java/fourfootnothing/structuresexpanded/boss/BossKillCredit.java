package fourfootnothing.structuresexpanded.boss;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.golem.GolemBoss;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterBoss;
import fourfootnothing.structuresexpanded.boss.motherspider.MotherSpiderBoss;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.boss.withered.WitheredBoss;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.Map;

// Boss kill advancements (Copper Clean-up, Army With No Leader, Four Little Piggies, Class Dismissed, Air Superiority, Bad Trade, Breaking The Ice, Mothers Passing, Slip and Slime, No More Protector, Withered Away) count for everyone in the fight (non-spectators within 45 blocks), not just whoever landed the last hit.
// Otherwise a group splitting the four piglins (or the camp pair) between players could never get them.
public class BossKillCredit {

    // boss tag -> advancement; each criterion is named after the tag
    private static final Map<String, String> KILLS = Map.ofEntries(
            Map.entry(CoppercaOrbitEvents.COPPERCA_TAG, "copper_temple/killed_copperca"),
            Map.entry(IllagerCampBosses.ALEXNOSEDER_TAG, "scout/army_with_no_leader"),
            Map.entry(IllagerCampBosses.RAVERPHALAS_TAG, "scout/army_with_no_leader"),
            Map.entry(NetherCageBosses.PORKY_TAG, "outpost/kill_piglin_nether_cage"),
            Map.entry(NetherCageBosses.PIGGY_TAG, "outpost/kill_piglin_nether_cage"),
            Map.entry(NetherCageBosses.PIGSPEARE_TAG, "outpost/kill_piglin_nether_cage"),
            Map.entry(NetherCageBosses.PIGTICUS_TAG, "outpost/kill_piglin_nether_cage"),
            Map.entry(PupilBoss.TAG, "tower/class_dismissed"),
            Map.entry(IllagossaBoss.TAG, "scout/air_superiority"),
            Map.entry(LancasterBoss.TAG, "sky/bad_trade"),
            Map.entry(IllusionerBoss.TAG, "ice_spire/breaking_the_ice"),
            Map.entry(MotherSpiderBoss.TAG, "outpost/mothers_passing"),
            Map.entry(SlimeKingBoss.TAG, "combat/slip_n_slime"),
            Map.entry(GolemBoss.TAG, "combat/no_more_protector"),
            Map.entry(WitheredBoss.TAG, "combat/withered_away"));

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
                double range = tag.equals(IllusionerBoss.TAG) ? IllusionerBoss.FIGHT_RANGE * 2 : StructureBosses.FIGHT_RANGE; // it can die at its arena's far side
                for (ServerPlayerEntity player : world.getPlayers(player -> !player.isSpectator() && player.squaredDistanceTo(entity) <= range * range)) {
                    ProgressAdvancements.grant(player, advancement, criterion);
                }
            }
        });
    }
}
