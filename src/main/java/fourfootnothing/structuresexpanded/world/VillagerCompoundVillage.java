package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.structure.Structure;

// In or near a villager compound counts as a village (ServerWorldMixin), so Bad Omen and both Revenges start their raids there
// and vanilla raids stay on. Its villagers were saved with homes and job sites at the build spot, so they don't claim the
// compound's beds and job blocks, and vanilla's occupied-POI check never sees a village there.
// Winning a raid there (vanilla: TickCriterionMixin, Revenges: RevengeRaids) gives Fortress.
public class VillagerCompoundVillage {

    private static final RegistryKey<Structure> COMPOUND = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("outpost/villager_compound"));

    // The structure's whole box (padded 12 blocks for its terrain blending), so gaps between pieces and its edges count too.
    public static boolean contains(ServerWorld world, BlockPos pos) {
        Structure compound = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(COMPOUND);
        return compound != null && world.isChunkLoaded(pos) && world.getStructureAccessor().getStructureAt(pos, compound).hasChildren();
    }

    public static void defended(ServerPlayerEntity player) {
        ProgressAdvancements.grant(player, "outpost/fortress", "defended");
    }
}
