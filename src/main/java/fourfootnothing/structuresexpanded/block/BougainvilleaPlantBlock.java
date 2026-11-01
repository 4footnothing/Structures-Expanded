package fourfootnothing.structuresexpanded.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.AbstractPlantBlock;
import net.minecraft.block.AbstractPlantStemBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.WorldView;

// The vine below a bougainvillea tip.
public class BougainvilleaPlantBlock extends AbstractPlantBlock {

    public static final MapCodec<BougainvilleaPlantBlock> CODEC = createCodec(BougainvilleaPlantBlock::new);
    private static final VoxelShape SHAPE = Block.createColumnShape(8.0, 0.0, 16.0);

    public BougainvilleaPlantBlock(Settings settings) {
        super(settings, Direction.UP, SHAPE, false);
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        return BougainvilleaBlock.canStandAt(world, pos);
    }

    @Override
    protected MapCodec<BougainvilleaPlantBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected AbstractPlantStemBlock getStem() {
        return (AbstractPlantStemBlock) ModBlocks.BOUGAINVILLEA;
    }
}
