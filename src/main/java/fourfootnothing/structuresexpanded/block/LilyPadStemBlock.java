package fourfootnothing.structuresexpanded.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidFillable;
import net.minecraft.block.LilyPadBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;

// Lily pad stem: hangs 0-3 blocks into the water under a worldgen lily pad (no item). bottom = the lowest one. Always waterlogged;
// turns back into water once nothing holds it (pad gone -> the whole stem goes).
public class LilyPadStemBlock extends Block implements FluidFillable {

    public static final MapCodec<LilyPadStemBlock> CODEC = createCodec(LilyPadStemBlock::new);
    public static final BooleanProperty BOTTOM = BooleanProperty.of("bottom");
    private static final VoxelShape SHAPE = Block.createColumnShape(8.0, 0.0, 16.0);

    public LilyPadStemBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(BOTTOM, true));
    }

    // Worldgen: a stem under a new pad (or none), as far down as the still water goes.
    public static void grow(WorldAccess world, BlockPos pad, Random random) {
        if (!isPad(world.getBlockState(pad))) {
            return;
        }
        int roll = random.nextInt(20), length = roll < 7 ? 0 : roll < 13 ? 1 : roll < 18 ? 2 : 3; // 35 / 30 / 25 / 10 %
        int depth = 0;
        while (depth < length && world.getBlockState(pad.down(depth + 1)).isOf(Blocks.WATER) && world.getFluidState(pad.down(depth + 1)).isStill()) {
            depth++;
        }
        for (int i = 1; i <= depth; i++) {
            world.setBlockState(pad.down(i), ModBlocks.LILY_PAD_STEM.getDefaultState().with(BOTTOM, i == depth), Block.NOTIFY_LISTENERS);
        }
    }

    private static boolean isPad(BlockState state) {
        return state.getBlock() instanceof LilyPadBlock || state.isOf(ModBlocks.LILY_PAD_BUNCH);
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        BlockState above = world.getBlockState(pos.up());
        return above.isOf(this) || isPad(above);
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction direction,
                                                   BlockPos neighborPos, BlockState neighborState, Random random) {
        if (!canPlaceAt(state, world, pos)) {
            return Blocks.WATER.getDefaultState();
        }
        tickView.scheduleFluidTick(pos, Fluids.WATER, Fluids.WATER.getTickRate(world));
        return direction == Direction.DOWN ? state.with(BOTTOM, !neighborState.isOf(this)) : state;
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return Fluids.WATER.getStill(false);
    }

    @Override
    public boolean canFillWithFluid(LivingEntity filler, BlockView world, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public boolean tryFillWithFluid(WorldAccess world, BlockPos pos, BlockState state, FluidState fluidState) {
        return false;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(BOTTOM);
    }

    @Override
    protected MapCodec<LilyPadStemBlock> getCodec() {
        return CODEC;
    }
}
