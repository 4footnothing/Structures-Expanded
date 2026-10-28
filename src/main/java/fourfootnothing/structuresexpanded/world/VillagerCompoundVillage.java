package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.structure.Structure;

// Inside a villager compound counts as a village (ServerWorldMixin), so Bad Omen and both Revenges start their raids there
// and vanilla raids stay on. Its villagers were saved with homes and job sites at the build spot, so they don't claim the
// compound's beds and job blocks, and vanilla's occupied-POI check never sees a village there.
public class VillagerCompoundVillage {

    private static final RegistryKey<Structure> COMPOUND = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("outpost/villager_compound"));

    public static boolean contains(ServerWorld world, BlockPos pos) {
        return world.isChunkLoaded(pos) && world.getStructureAccessor().getStructureContaining(pos, entry -> entry.matchesKey(COMPOUND)).hasChildren();
    }
}
