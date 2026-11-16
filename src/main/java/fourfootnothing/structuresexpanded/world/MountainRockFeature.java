package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.BlockState;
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

// The surface of our mountains: vanilla's surface gives a biome it doesn't know grass everywhere, cliffs included. Runs once a chunk
// before anything grows: a column standing 3 or more over or under a neighbour gets stone for its grass and dirt, and the alpine
// taiga's other columns over the snow line (about y 185, wandering) get snow blocks, as on vanilla's jagged peaks (no trees up there).
public class MountainRockFeature extends Feature<DefaultFeatureConfig> {

    private static final int STEEP = 3, DEPTH = 6, SNOW_LINE = 185, SNOW_DEPTH = 3;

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
                boolean alpine = biome.matchesKey(ModBiomes.ALPINE_TAIGA), steep = steep(world, x, z, top);
                boolean snow = alpine && !steep && top >= SNOW_LINE + Biome.FOLIAGE_NOISE.sample(x / 60.0, z / 60.0, false) * 12;
                if (!alpine && !biome.matchesKey(ModBiomes.MONTANE_JUNGLE) || !steep && !snow) {
                    continue;
                }
                BlockState cover = (snow ? Blocks.SNOW_BLOCK : Blocks.STONE).getDefaultState();
                for (int y = top - 1; y >= top - (snow ? SNOW_DEPTH : DEPTH); y--) {
                    if (world.getBlockState(pos.setY(y)).isIn(BlockTags.DIRT)) {
                        world.setBlockState(pos, cover, 2);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    private static boolean steep(StructureWorldAccess world, int x, int z, int top) {
        for (Direction side : Direction.Type.HORIZONTAL) {
            if (Math.abs(world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x + side.getOffsetX(), z + side.getOffsetZ()) - top) >= STEEP) {
                return true;
            }
        }
        return false;
    }
}
