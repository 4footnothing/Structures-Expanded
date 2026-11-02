package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;

import java.util.Map;
import java.util.Set;

// Every grown tree, worldgen or sapling, dips sparse leaves under its canopy. Each matches the leaf above it, so azalea trees mix both kinds.
public final class SparseLeaves {

    public static final int CLEARANCE = 2; // air kept under a sparse block, so it stays the lowest block of its column
    private static final float CHANCE = 0.2F;
    private static final Map<Block, Float> CHANCES = Map.of(Blocks.MANGROVE_LEAVES, 0.3F, Blocks.PALE_OAK_LEAVES, 0.15F);

    private SparseLeaves() {
    }

    public static void decorate(StructureWorldAccess world, Set<BlockPos> leaves, Random random) {
        if (!world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_PLANTS)) {
            return;
        }
        for (BlockPos leaf : leaves) {
            Block block = world.getBlockState(leaf).getBlock();
            Block sparse = ModBlocks.SPARSE_LEAVES.get(block);
            if (sparse != null && random.nextFloat() < CHANCES.getOrDefault(block, CHANCE) && roomUnder(world, leaf)) {
                world.setBlockState(leaf.down(), sparse.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
    }

    private static boolean roomUnder(StructureWorldAccess world, BlockPos leaf) {
        for (int down = 1; down <= CLEARANCE + 1; down++) { // the sparse block itself + the clearance
            if (!world.isAir(leaf.down(down))) {
                return false;
            }
        }
        return true;
    }
}
