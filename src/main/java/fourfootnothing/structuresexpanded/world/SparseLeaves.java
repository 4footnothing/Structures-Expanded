package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.StructureWorldAccess;

import java.util.Map;
import java.util.Set;

// Every grown tree, worldgen or sapling, dips sparse leaves under its canopy. Each matches the leaf above it, so azalea trees mix both kinds.
public final class SparseLeaves {

    public static final int CLEARANCE = 2; // air kept under a sparse block, so it stays the lowest block of its column
    private static final float CHANCE = 0.24F;
    private static final Map<Block, Float> CHANCES = Map.of(Blocks.MANGROVE_LEAVES, 0.36F, Blocks.PALE_OAK_LEAVES, 0.18F);
    private static final float NEAR_GROUND = 0.1F; // leaves one block above the ground: the sparse block would reach it

    private SparseLeaves() {
    }

    public static void decorate(StructureWorldAccess world, Set<BlockPos> leaves, Random random) {
        GameRules rules = world.toServerWorld().getGameRules();
        if (!rules.getBoolean(StructureSettings.CUSTOM_PLANTS) || !rules.getBoolean(StructureSettings.SPARSE_LEAVES)) {
            return;
        }
        for (BlockPos leaf : leaves) {
            Block block = world.getBlockState(leaf).getBlock();
            Block sparse = ModBlocks.SPARSE_LEAVES.get(block);
            if (sparse != null && random.nextFloat() < CHANCES.getOrDefault(block, CHANCE) * room(world, leaf)) {
                world.setBlockState(leaf.down(), sparse.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
    }

    // How much of the chance the space under a leaf allows: none over other leaves or under a filled gap, so sparse stays the lowest in its column.
    private static float room(StructureWorldAccess world, BlockPos leaf) {
        if (!world.isAir(leaf.down())) {
            return 0;
        }
        for (int down = 2; down <= CLEARANCE + 1; down++) {
            if (world.getBlockState(leaf.down(down)).isIn(BlockTags.LEAVES)) {
                return 0;
            }
        }
        BlockPos below = leaf.down(2);
        return world.isAir(below) ? 1 : world.getBlockState(below).isSolidBlock(world, below) ? NEAR_GROUND : 0;
    }
}
