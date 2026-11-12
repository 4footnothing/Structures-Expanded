package fourfootnothing.structuresexpanded.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.Fertilizable;
import net.minecraft.block.FluidFillable;
import net.minecraft.block.LilyPadBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;

// Lily pad stem: hangs 0-3 blocks into the water under a worldgen vanilla lily pad (no item). bottom = the lowest one. Always waterlogged;
// turns back into water once nothing holds it (pad gone -> the whole stem goes; a pad bone mealed into a flower pad keeps it).
// Bone meal on any of it adds a block at the bottom while there is still water under it.
public class LilyPadStemBlock extends Block implements FluidFillable, Fertilizable {

    public static final MapCodec<LilyPadStemBlock> CODEC = createCodec(LilyPadStemBlock::new);
    public static final BooleanProperty BOTTOM = BooleanProperty.of("bottom");
    private static final VoxelShape SHAPE = Block.createColumnShape(8.0, 0.0, 16.0);

    public LilyPadStemBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(BOTTOM, true));
    }

    // Worldgen: a stem under a new pad (or none), as far down as the still water goes.
    public static void grow(WorldAccess world, BlockPos pad, Random random) {
        if (!world.getBlockState(pad).isOf(Blocks.LILY_PAD)) {
            return;
        }
        int roll = random.nextInt(20), length = roll < 5 ? 0 : roll < 11 ? 1 : roll < 17 ? 2 : 3; // 25 / 30 / 30 / 15 %
        int depth = 0;
        while (depth < length && world.getBlockState(pad.down(depth + 1)).isOf(Blocks.WATER) && world.getFluidState(pad.down(depth + 1)).isStill()) {
            depth++;
        }
        for (int i = 1; i <= depth; i++) {
            world.setBlockState(pad.down(i), ModBlocks.LILY_PAD_STEM.getDefaultState().with(BOTTOM, i == depth), Block.NOTIFY_LISTENERS);
        }
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        BlockState above = world.getBlockState(pos.up());
        return above.isOf(this) || above.getBlock() instanceof LilyPadBlock;
    }

    // The water block under the stem's lowest block.
    private BlockPos below(WorldView world, BlockPos pos) {
        BlockPos.Mutable at = pos.mutableCopy();
        while (world.getBlockState(at).isOf(this)) {
            at.move(Direction.DOWN);
        }
        return at.toImmutable();
    }

    @Override
    public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) {
        BlockPos below = below(world, pos);
        return world.getBlockState(below).isOf(Blocks.WATER) && world.getFluidState(below).isStill();
    }

    @Override
    public boolean canGrow(World world, Random random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
        world.setBlockState(below(world, pos), getDefaultState()); // the block above turns non-bottom on the neighbour update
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
