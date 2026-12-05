package fourfootnothing.structuresexpanded.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.LilyPadBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;

// A lily pad with a flower on it (water hyacinths, white / red water lily). Made by using the flower on a lily pad (LilyPadFlowerItem); drops both again.
// Everything else (floats on water, boats break it, walkable pad) is the vanilla lily pad.
public class LilyPadFlowerBlock extends LilyPadBlock {

    private static final VoxelShape FLOWER = Block.createColumnShape(8.0, 0.0, 14.0);

    public LilyPadFlowerBlock(Settings settings) {
        super(settings);
    }

    // The flower can be aimed at, but only the pad is solid.
    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return VoxelShapes.union(super.getOutlineShape(state, world, pos, context), FLOWER);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return super.getOutlineShape(state, world, pos, context);
    }
}
