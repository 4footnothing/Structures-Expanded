package fourfootnothing.structuresexpanded.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockState;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

// Thick dry grass: a two-block dry plant that grows where dry grass can (sand, terracotta, dirt).
public class ThickDryGrassBlock extends TallPlantBlock {

    public static final MapCodec<ThickDryGrassBlock> CODEC = createCodec(ThickDryGrassBlock::new);

    public ThickDryGrassBlock(Settings settings) {
        super(settings);
    }

    @Override
    public MapCodec<ThickDryGrassBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
        return floor.isIn(BlockTags.DRY_VEGETATION_MAY_PLACE_ON);
    }
}
