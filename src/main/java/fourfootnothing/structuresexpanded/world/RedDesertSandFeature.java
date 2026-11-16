package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

// The red desert's ground: vanilla's surface gives a biome it doesn't know grass and dirt (stone where the basin was cut deep).
// Runs once a chunk before anything grows: every column of the biome gets 4 red sand on 4 red sandstone.
public class RedDesertSandFeature extends Feature<DefaultFeatureConfig> {

    private static final int SAND = 4, DEPTH = 8;

    public RedDesertSandFeature() {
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
                if (!world.getBiome(pos.set(x, top, z)).matchesKey(ModBiomes.RED_DESERT)) {
                    continue;
                }
                for (int depth = 1; depth <= DEPTH; depth++) {
                    BlockState state = world.getBlockState(pos.setY(top - depth));
                    if (state.isOpaqueFullCube() && !state.isOf(Blocks.BEDROCK)) {
                        world.setBlockState(pos, (depth <= SAND ? Blocks.RED_SAND : Blocks.RED_SANDSTONE).getDefaultState(), 2);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }
}
