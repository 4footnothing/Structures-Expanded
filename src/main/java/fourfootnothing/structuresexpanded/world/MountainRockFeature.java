package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.Blocks;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

// Bare rock on the steep parts of our mountains: vanilla's surface gives a biome it doesn't know grass everywhere, cliffs included.
// Runs once a chunk before anything grows: a column standing 3 or more (alpine taiga: 4) over or under a neighbour gets stone for its grass and dirt.
public class MountainRockFeature extends Feature<DefaultFeatureConfig> {

    private static final int STEEP = 3, ALPINE_STEEP = 4, DEPTH = 6; // the alpine slopes keep more soil for their trees

    public MountainRockFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        BlockPos.Mutable pos = new BlockPos.Mutable();
        boolean changed = false;
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                int top = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z);
                if (top < Mountains.BIOME_HEIGHT) {
                    continue;
                }
                RegistryEntry<Biome> biome = world.getBiome(pos.set(x, top, z));
                boolean alpine = biome.matchesKey(ModBiomes.ALPINE_TAIGA);
                if (!alpine && !biome.matchesKey(ModBiomes.MONTANE_JUNGLE) || !steep(world, x, z, top, alpine ? ALPINE_STEEP : STEEP)) {
                    continue;
                }
                for (int y = top - 1; y >= top - DEPTH; y--) {
                    if (world.getBlockState(pos.setY(y)).isIn(BlockTags.DIRT)) {
                        world.setBlockState(pos, Blocks.STONE.getDefaultState(), 2);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    private static boolean steep(StructureWorldAccess world, int x, int z, int top, int steep) {
        for (Direction side : Direction.Type.HORIZONTAL) {
            if (Math.abs(world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x + side.getOffsetX(), z + side.getOffsetZ()) - top) >= steep) {
                return true;
            }
        }
        return false;
    }
}
