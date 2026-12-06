package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

// The calcite cliffs' rock, before anything grows: every raised column (CalciteCliffs) down to y 40 on the top and rim (within 2 of the highest
// ground 4 blocks round, above the sea) is grass, 1-2 dirt,
// a short band of dirt and diorite mixed, then calcite with diorite pockets; columns down the face are calcite to their top. So the faces show white under a green rim with a soft
// brown-grey edge. The beach's sandstone becomes diorite.
public class CalciteCliffsFeature extends Feature<DefaultFeatureConfig> {

    private static final int BOTTOM = 40, BAND = 2, RIM = 2, AROUND = 4; // soil only within RIM of the highest ground AROUND blocks round
    private static final double POCKETS = 0.62; // diorite where the noise passes this
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0xCA1C17EL));

    public CalciteCliffsFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        if (!(world.toServerWorld().getChunkManager().getNoiseConfig().getNoiseRouter().finalDensity() instanceof MountainDensity density)) {
            return false;
        }
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        BlockPos.Mutable pos = new BlockPos.Mutable();
        boolean changed = false;
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                int cx = x, cz = z;
                if (CalciteCliffs.raise(density.seed(), density.temperature(), density.depth(), x, z, () -> CalciteCliffs.ground(density.depth(), cx, cz)) <= 0) {
                    continue;
                }
                int top = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z) - 1;
                boolean dry = top >= world.getSeaLevel(), rim = top >= highest(world, x, z) - RIM; // the face under the rim: white to its top
                int dirt = 1 + (NOISE.sample(x / 9.0, z / 9.0) > 0 ? 1 : 0);
                for (int y = top; y >= BOTTOM; y--) {
                    BlockState state = world.getBlockState(pos.set(x, y, z));
                    if (!rock(state)) {
                        continue;
                    }
                    int depth = top - y;
                    BlockState block = !dry || !rim ? stone(x, y, z) // under the sea and down the face: no soil
                            : depth == 0 ? Blocks.GRASS_BLOCK.getDefaultState()
                            : depth <= dirt ? Blocks.DIRT.getDefaultState()
                            : depth <= dirt + BAND ? (MathHelper.hashCode(x, y, z) % 3 == 0 ? Blocks.DIRT : Blocks.DIORITE).getDefaultState()
                            : stone(x, y, z);
                    if (block != state) {
                        world.setBlockState(pos, block, 2);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    private static int highest(StructureWorldAccess world, int x, int z) {
        int highest = Integer.MIN_VALUE;
        for (int dx = -AROUND; dx <= AROUND; dx++) {
            for (int dz = -AROUND; dz <= AROUND; dz++) {
                highest = Math.max(highest, world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x + dx, z + dz) - 1);
            }
        }
        return highest;
    }

    // Calcite with diorite pockets.
    private static BlockState stone(int x, int y, int z) {
        return (NOISE.sample(x / 7.0, y / 5.0, z / 7.0) > POCKETS ? Blocks.DIORITE : Blocks.CALCITE).getDefaultState();
    }

    private static boolean rock(BlockState state) {
        return state.isIn(BlockTags.DIRT) || state.isIn(BlockTags.BASE_STONE_OVERWORLD) || state.isIn(BlockTags.SAND) || state.isOf(Blocks.GRAVEL)
                || state.isOf(Blocks.CLAY) || state.isOf(Blocks.SANDSTONE) || state.isOf(Blocks.SMOOTH_SANDSTONE) || state.isOf(Blocks.CALCITE);
    }
}
