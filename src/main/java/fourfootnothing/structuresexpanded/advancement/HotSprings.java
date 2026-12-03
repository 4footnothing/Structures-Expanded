package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.world.LavaPoolsFeature;
import fourfootnothing.structuresexpanded.world.ModBiomes;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;

// Hot Hot Hot Springs: burnt to death by lava in the lava pools biome, standing in one of its generated springs (LavaPoolsFeature.inPool),
// so lava a player poured somewhere else in the biome doesn't count.
public final class HotSprings {

    private HotSprings() {
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity player && source.isOf(DamageTypes.LAVA) && player.getWorld() instanceof ServerWorld world
                    && world.getRegistryKey() == World.OVERWORLD && world.getBiome(player.getBlockPos()).matchesKey(ModBiomes.LAVA_POOLS)
                    && LavaPoolsFeature.inPool(world, player.getBlockX(), player.getBlockZ())) {
                ProgressAdvancements.grant(player, "explorer/hot_hot_hot_springs", "burnt");
            }
        });
    }
}
