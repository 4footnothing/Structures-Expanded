package fourfootnothing.structuresexpanded.world;

import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.structure.Structure;

import java.util.Map;

// Our flying structures start at a fixed height, which our mountains reach past: one is dropped where a mountain comes within
// MARGIN blocks under it anywhere in its reach (checked every 16 blocks). The balloon parade measures the ground itself.
// Called from StructureMixin.
public class MountainClearance {

    private static final int MARGIN = 24;
    private static final Map<String, Integer> REACH = Map.of("hot_air_balloon", 16, "illager_airship", 64, "trading_airship", 48); // blocks round the start

    public static boolean blocked(Structure structure, Structure.Context context, BlockPos at) {
        Identifier id = context.dynamicRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getId(structure);
        Integer reach = id == null ? null : REACH.get(id.getPath());
        if (reach == null || !(context.noiseConfig().getNoiseRouter().finalDensity() instanceof MountainDensity density)) {
            return false;
        }
        for (int x = at.getX() - reach; x <= at.getX() + reach; x += 16) {
            for (int z = at.getZ() - reach; z <= at.getZ() + reach; z += 16) {
                Mountains.Mountain mountain = density.at(x, z);
                if (mountain != null && !mountain.basin() && mountain.height(x, z) > at.getY() - MARGIN) {
                    return true;
                }
            }
        }
        return false;
    }
}
