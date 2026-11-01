package fourfootnothing.structuresexpanded.block;

import com.mojang.serialization.MapCodec;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.block.AbstractPlantStemBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.VineLogic;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.WorldView;

// Tip of a hanging vine: grows down by itself and with bone meal, hangs from dirt, leaves and natural stone (tag spanish_moss_supports).
public class SpanishMossBlock extends AbstractPlantStemBlock {

    public static final MapCodec<SpanishMossBlock> CODEC = createCodec(SpanishMossBlock::new);
    public static final TagKey<Block> SUPPORTS = TagKey.of(RegistryKeys.BLOCK, Structuresexpanded.id("spanish_moss_supports"));
    private static final VoxelShape SHAPE = Block.createColumnShape(14.0, 0.0, 16.0);

    public SpanishMossBlock(Settings settings) {
        super(settings, Direction.DOWN, SHAPE, false, 0.1);
    }

    // Shared with SpanishMossPlantBlock. Not vanilla's check: leaves report no solid sides.
    static boolean canHangAt(WorldView world, BlockPos pos) {
        BlockState above = world.getBlockState(pos.up());
        return above.isIn(SUPPORTS) || above.isOf(ModBlocks.SPANISH_MOSS) || above.isOf(ModBlocks.SPANISH_MOSS_PLANT);
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        return canHangAt(world, pos);
    }

    @Override
    protected MapCodec<SpanishMossBlock> getCodec() {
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
        return ModBlocks.SPANISH_MOSS_PLANT;
    }
}
