package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.mixin.world.SinglePoolElementAccessor;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.structure.pool.SinglePoolElement;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.structure.Structure;

import java.util.Map;

// Advancements that want every variant of a structure (location triggers only know the structure): a player inside one of these
// structures gets the criterion named after the template they're in (raft_2, trading_1, hot_air_balloon_7...).
// Tied To The Sea: every raft and trading boat; Fly High: every hot air balloon (its parade and airships use location triggers).
public class VariantAdvancements {

    private static final int INTERVAL = 40;
    private static final Map<RegistryKey<Structure>, String> ADVANCEMENTS = Map.of(
            key("raft/raft"), "waterborne/tied_to_the_sea",
            key("trading_boat/trading_boat"), "waterborne/tied_to_the_sea",
            key("hot_air_balloon"), "sky/fly_high");

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(VariantAdvancements::tick);
    }

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % INTERVAL != 0) {
            return;
        }
        ServerWorld world = server.getOverworld();
        for (ServerPlayerEntity player : world.getPlayers(player -> !player.isSpectator())) {
            BlockPos pos = player.getBlockPos();
            for (Map.Entry<RegistryKey<Structure>, String> entry : ADVANCEMENTS.entrySet()) {
                StructureStart start = world.getStructureAccessor().getStructureContaining(pos, structure -> structure.matchesKey(entry.getKey()));
                if (!start.hasChildren()) {
                    continue;
                }
                for (StructurePiece piece : start.getChildren()) {
                    if (piece instanceof PoolStructurePiece pool && pool.getPoolElement() instanceof SinglePoolElement element
                            && piece.getBoundingBox().contains(pos)) {
                        ((SinglePoolElementAccessor) element).structuresexpanded$getLocation().left()
                                .ifPresent(template -> ScoutParties.grant(player, entry.getValue(), template.getPath().substring(template.getPath().lastIndexOf('/') + 1)));
                    }
                }
            }
        }
    }

    private static RegistryKey<Structure> key(String path) {
        return RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id(path));
    }
}
