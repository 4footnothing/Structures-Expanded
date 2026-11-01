package fourfootnothing.structuresexpanded.block;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;

// Hangs under leaves and wood (tag mangrove_leaves_sparse_supports) whose underside is a full face, so mangroves dip down a bit more.
// Five faces, open at the bottom, nothing to bump into. Not a LeavesBlock: it can't decay by itself, it falls with whatever holds it.
public class MangroveLeavesSparseBlock extends Block {

    private static final TagKey<Block> SUPPORTS = TagKey.of(RegistryKeys.BLOCK, Structuresexpanded.id("mangrove_leaves_sparse_supports"));

    public MangroveLeavesSparseBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        BlockPos above = pos.up();
        BlockState holder = world.getBlockState(above);
        return holder.isIn(BlockTags.LEAVES) || (holder.isIn(SUPPORTS) && holder.isSideSolidFullSquare(world, above, Direction.DOWN)); // leaves report no solid sides
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction direction,
                                                   BlockPos neighborPos, BlockState neighborState, Random random) {
        return direction == Direction.UP && !canPlaceAt(state, world, pos) ? Blocks.AIR.getDefaultState() : state;
    }
}
