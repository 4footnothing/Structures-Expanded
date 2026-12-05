package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

// The calcite cliffs' rock, before anything grows: every raised column (CalciteCliffs) is calcite from its top down to y 40, but for its grass
// on the flat; a column standing 3 or more over or under a neighbour (the face, the slopes' steps) is calcite to the top, so the cliffs show white. The beach's sandstone under them becomes diorite.
public class CalciteCliffsFeature extends Feature<DefaultFeatureConfig> {

    private static final int STEEP = 3, BOTTOM = 40;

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
        BlockState calcite = Blocks.CALCITE.getDefaultState();
        boolean changed = false;
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                double ground = CalciteCliffs.ground(density.depth(), x, z);
                if (CalciteCliffs.raise(density.seed(), density.temperature(), density.depth(), x, z, ground) <= 0) {
                    continue;
                }
                int top = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z) - 1;
                boolean grass = !steep(world, x, z, top + 1);
                for (int y = top; y >= BOTTOM; y--) {
                    BlockState state = world.getBlockState(pos.set(x, y, z));
                    if (y == top && grass && state.isOf(Blocks.GRASS_BLOCK)) {
                        continue;
                    }
                    if (state.isOf(Blocks.SANDSTONE) || state.isOf(Blocks.SMOOTH_SANDSTONE)) {
                        world.setBlockState(pos, Blocks.DIORITE.getDefaultState(), 2); // the beach's sandstone
                        changed = true;
                    } else if (state.isIn(BlockTags.DIRT) || state.isIn(BlockTags.BASE_STONE_OVERWORLD) || state.isIn(BlockTags.SAND) || state.isOf(Blocks.GRAVEL) || state.isOf(Blocks.CLAY)) {
                        world.setBlockState(pos, calcite, 2);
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
