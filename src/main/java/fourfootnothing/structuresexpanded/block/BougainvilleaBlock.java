package fourfootnothing.structuresexpanded.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.AbstractPlantStemBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.VineLogic;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.WorldView;

// Tip of an upward vine (a glow berry vine the other way up): grows by itself and with bone meal, stands where grass can.
public class BougainvilleaBlock extends AbstractPlantStemBlock {

    public static final MapCodec<BougainvilleaBlock> CODEC = createCodec(BougainvilleaBlock::new);
    private static final VoxelShape SHAPE = Block.createColumnShape(8.0, 0.0, 15.0);

    public BougainvilleaBlock(Settings settings) {
        super(settings, Direction.UP, SHAPE, false, 0.1);
    }

    // On more of the vine, or on what grass stands on (shared with BougainvilleaPlantBlock).
    static boolean canStandAt(WorldView world, BlockPos pos) {
        BlockState below = world.getBlockState(pos.down());
        return below.isOf(ModBlocks.BOUGAINVILLEA) || below.isOf(ModBlocks.BOUGAINVILLEA_PLANT) || Blocks.SHORT_GRASS.getDefaultState().canPlaceAt(world, pos);
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        return canStandAt(world, pos);
    }

    @Override
    protected MapCodec<BougainvilleaBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected int getGrowthLength(Random random) {
        return VineLogic.getGrowthLength(random);
    }

    @Override
    protected boolean chooseStemState(BlockState state) {
        return VineLogic.isValidForWeepingStem(state);
    }

    @Override
    protected Block getPlant() {
        return ModBlocks.BOUGAINVILLEA_PLANT;
    }
}
