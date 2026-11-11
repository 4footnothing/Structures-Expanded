package fourfootnothing.structuresexpanded.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Fertilizable;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;

// Mycena (brown, orange, pink; blue in MycenaBlueBlock): one small mushroom a block on any solid floor, set off-centre like flowers
// (offset XZ in its settings). Doesn't spread by itself; bone meal sets a new one on a free floor within 2 blocks (a step up or down).
public class MycenaBlock extends PlantBlock implements Fertilizable {

    public static final MapCodec<MycenaBlock> CODEC = createCodec(MycenaBlock::new);
    private static final int SPREAD_TRIES = 8;
    private final VoxelShape shape;

    public MycenaBlock(Settings settings) {
        this(settings, 12);
    }

    public MycenaBlock(Settings settings, int height) {
        super(settings);
        this.shape = Block.createCuboidShape(4, 0, 4, 12, height, 12);
    }

    @Override
    protected MapCodec<? extends PlantBlock> getCodec() {
        return CODEC;
    }

    // The state a new one gets at a spot (blue picks its look from the spot).
    protected BlockState stateAt(BlockPos pos) {
        return getDefaultState();
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        return stateAt(context.getBlockPos());
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shape.offset(state.getModelOffset(pos));
    }

    @Override
    protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
        return floor.isSideSolidFullSquare(world, pos, Direction.UP);
    }

    @Override
    public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public boolean canGrow(World world, Random random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
        for (int i = 0; i < SPREAD_TRIES; i++) {
            BlockPos spot = pos.add(random.nextInt(5) - 2, random.nextInt(3) - 1, random.nextInt(5) - 2);
            BlockState mycena = stateAt(spot);
            if (world.isAir(spot) && mycena.canPlaceAt(world, spot)) {
                world.setBlockState(spot, mycena);
                return;
            }
        }
    }
}
