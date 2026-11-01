package fourfootnothing.structuresexpanded.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.FlowerbedBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldView;

import java.util.Map;

// 1-4 small mushrooms in one block: pink petals' stacking, on anything with a solid top (cave floors, fallen logs) or a solid side.
// On a wall (WALL) the floor model is turned on its side and HORIZONTAL_FACING points away from the wall, like a lever.
public class AnthracophyllumBlock extends FlowerbedBlock {

    public static final BooleanProperty WALL = BooleanProperty.of("wall");
    private static final Map<Direction, VoxelShape> WALL_SHAPES = VoxelShapes.createHorizontalFacingShapeMap(Block.createCuboidShape(0, 0, 13, 16, 16, 16));

    public AnthracophyllumBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(WALL, false));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        super.appendProperties(builder);
        builder.add(WALL);
    }

    @Override
    protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
        return floor.isSideSolidFullSquare(world, pos, Direction.UP);
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        if (!state.get(WALL)) {
            return super.canPlaceAt(state, world, pos);
        }
        Direction facing = state.get(HORIZONTAL_FACING);
        BlockPos wall = pos.offset(facing.getOpposite());
        return world.getBlockState(wall).isSideSolidFullSquare(world, wall, facing);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        Direction side = context.getSide();
        if (side.getAxis().isHorizontal() && !context.getWorld().getBlockState(context.getBlockPos()).isOf(this)) {
            BlockState onWall = getDefaultState().with(WALL, true).with(HORIZONTAL_FACING, side);
            if (onWall.canPlaceAt(context.getWorld(), context.getBlockPos())) {
                return onWall;
            }
        }
        return super.getPlacementState(context); // on the floor, or one more mushroom on a bunch that's already there
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(WALL) ? WALL_SHAPES.get(state.get(HORIZONTAL_FACING)) : super.getOutlineShape(state, world, pos, context);
    }
}
