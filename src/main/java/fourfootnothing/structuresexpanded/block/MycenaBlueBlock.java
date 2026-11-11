package fourfootnothing.structuresexpanded.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.PlantBlock;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

// Mycena blue: one of four looks (VARIANT, picked by the spot so client and server agree), its caps glow (light 3 + variant).
public class MycenaBlueBlock extends MycenaBlock {

    public static final MapCodec<MycenaBlueBlock> CODEC = createCodec(MycenaBlueBlock::new);
    public static final IntProperty VARIANT = IntProperty.of("variant", 1, 4);

    public MycenaBlueBlock(Settings settings) {
        super(settings, 9);
        setDefaultState(getDefaultState().with(VARIANT, 1));
    }

    @Override
    protected MapCodec<? extends PlantBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(VARIANT);
    }

    @Override
    protected BlockState stateAt(BlockPos pos) {
        return getDefaultState().with(VARIANT, 1 + (int) Math.floorMod(MathHelper.hashCode(pos), 4L));
    }
}
