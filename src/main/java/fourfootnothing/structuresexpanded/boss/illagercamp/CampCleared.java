package fourfootnothing.structuresexpanded.boss.illagercamp;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.Box;

// Camp Cleared (outpost/kill_vindicator_illager_camp): when an illager (or ravager) dies in an illager camp and no raider is left alive
// in or near it, Alexnoseder and Raverphalas included, everyone in the fight gets it. Only loaded mobs are counted.
public class CampCleared {

    private static final int NEAR = 16;   // raiders this far outside the camp still count as its own
    private static final int BOSSES = 64; // the pair may have chased someone further out

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof RaiderEntity) || !(entity.getWorld() instanceof ServerWorld world)) {
                return;
            }
            BlockBox camp = BossArenas.structureBox(world, entity.getBlockPos(), IllagerCampBosses.CAMP);
            if (camp == null) {
                return;
            }
            Box area = Box.from(camp);
            boolean left = !world.getEntitiesByClass(RaiderEntity.class, area.expand(NEAR), LivingEntity::isAlive).isEmpty()
                    || !world.getEntitiesByClass(RaiderEntity.class, area.expand(BOSSES), raider -> raider.isAlive()
                    && (raider.getCommandTags().contains(IllagerCampBosses.ALEXNOSEDER_TAG) || raider.getCommandTags().contains(IllagerCampBosses.RAVERPHALAS_TAG))).isEmpty();
            if (left) {
                return;
            }
            for (ServerPlayerEntity player : world.getPlayers(player -> !player.isSpectator()
                    && player.squaredDistanceTo(entity) <= StructureBosses.FIGHT_RANGE * StructureBosses.FIGHT_RANGE)) {
                ProgressAdvancements.grant(player, "outpost/kill_vindicator_illager_camp", "cleared");
            }
        });
    }
}
