package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.world.LavaPoolsFeature;
import fourfootnothing.structuresexpanded.world.ModBiomes;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Hot Hot Hot Springs: burnt to death by lava in the lava pools biome, standing in one of its generated springs (LavaPoolsFeature.inPool),
// so lava a player poured somewhere else in the biome doesn't count.
public final class HotSprings {

    private static final int SOAK_SECONDS = 30;
    private static final Map<UUID, Integer> SOAKED = new HashMap<>(); // seconds in a spring so far

    private HotSprings() {
    }

    public static void register() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SOAKED.remove(handler.getPlayer().getUuid())); // logging out starts over
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity player && source.isOf(DamageTypes.LAVA) && player.getWorld() instanceof ServerWorld world
                    && world.getRegistryKey() == World.OVERWORLD && world.getBiome(player.getBlockPos()).matchesKey(ModBiomes.LAVA_POOLS)
                    && LavaPoolsFeature.inPool(world, player.getBlockX(), player.getBlockZ())) {
                ProgressAdvancements.grant(player, "explorer/hot_hot_hot_springs", "burnt");
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 == 0) {
                server.getPlayerManager().getPlayerList().forEach(HotSprings::soak);
            }
        });
    }

    // It's Not As Hot As You Think: 30 seconds in a row in a lava pools spring; leaving it, dying or logging out starts over.
    private static void soak(ServerPlayerEntity player) {
        if (player.isAlive() && player.isInLava() && player.getWorld() instanceof ServerWorld world && world.getRegistryKey() == World.OVERWORLD
                && world.getBiome(player.getBlockPos()).matchesKey(ModBiomes.LAVA_POOLS) && LavaPoolsFeature.inPool(world, player.getBlockX(), player.getBlockZ())) {
            if (SOAKED.merge(player.getUuid(), 1, Integer::sum) >= SOAK_SECONDS) {
                ProgressAdvancements.grant(player, "explorer/its_not_as_hot_as_you_think", "stayed");
            }
        } else {
            SOAKED.remove(player.getUuid());
        }
    }
}
