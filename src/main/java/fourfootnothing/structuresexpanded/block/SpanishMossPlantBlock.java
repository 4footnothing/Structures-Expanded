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

// The vine above a Spanish moss tip.
public class SpanishMossPlantBlock extends AbstractPlantBlock {

    public static final MapCodec<SpanishMossPlantBlock> CODEC = createCodec(SpanishMossPlantBlock::new);
    private static final VoxelShape SHAPE = Block.createColumnShape(14.0, 0.0, 16.0);

    public SpanishMossPlantBlock(Settings settings) {
        super(settings, Direction.DOWN, SHAPE, false);
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        return SpanishMossBlock.canHangAt(world, pos);
    }

    @Override
    protected MapCodec<SpanishMossPlantBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected AbstractPlantStemBlock getStem() {
        return (AbstractPlantStemBlock) ModBlocks.SPANISH_MOSS;
    }
}
