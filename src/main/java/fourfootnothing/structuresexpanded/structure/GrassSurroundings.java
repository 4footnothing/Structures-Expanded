package fourfootnothing.structuresexpanded.structure;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;

// Sand and gravel round a structure turn to grass in patches that thin out with distance, so one that lands on a biome's edge blends in.
public final class GrassSurroundings {

    private static final int REACH = 12;              // a structure's chunks only reach this far past its box
    private static final int MAX_STEP = 6;            // ground further than this from the structure's base is left alone
    private static final double PATCHES = 0.55, BROAD = 0.09, FINE = 0.27;
    private static final float PLANTS = 0.3F;

    public static void grow(StructureWorldAccess world, Random random, BlockBox chunk, BlockBox structure) {
        for (int x = chunk.getMinX(); x <= chunk.getMaxX(); x++) {
            for (int z = chunk.getMinZ(); z <= chunk.getMaxZ(); z++) {
                int dx = Math.max(Math.max(structure.getMinX() - x, x - structure.getMaxX()), 0);
                int dz = Math.max(Math.max(structure.getMinZ() - z, z - structure.getMaxZ()), 0);
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > 0 && distance <= REACH && 1 - distance / REACH + patch(x, z) * PATCHES > 0.25) {
                    cover(world, random, world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).down(), structure.getMinY());
                }
            }
        }
    }

    // The same on both sides of a chunk line.
    private static double patch(int x, int z) {
        return Biome.FOLIAGE_NOISE.sample(x * BROAD, z * BROAD, false) * 0.7 + Biome.FOLIAGE_NOISE.sample(x * FINE + 40, z * FINE + 40, false) * 0.3;
    }

    private static void cover(StructureWorldAccess world, Random random, BlockPos top, int base) {
        BlockState state = world.getBlockState(top);
        if ((state.isIn(BlockTags.SAND) || state.isOf(Blocks.GRAVEL)) && world.getFluidState(top.up()).isEmpty() && Math.abs(top.getY() - base) <= MAX_STEP) {
            world.setBlockState(top, Blocks.GRASS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
            world.setBlockState(top.down(), Blocks.DIRT.getDefaultState(), Block.NOTIFY_LISTENERS);
            if (random.nextFloat() < PLANTS && world.isAir(top.up())) {
                world.setBlockState(top.up(), Blocks.SHORT_GRASS.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
    }
}
