package fourfootnothing.structuresexpanded.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.PlantBlock;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;

// Mycena blue: one of three looks (VARIANT, picked by the spot so client and server agree), its caps glow (light 3 + variant).
public class MycenaBlueBlock extends MycenaBlock {

    public static final MapCodec<MycenaBlueBlock> CODEC = createCodec(MycenaBlueBlock::new);
    public static final IntProperty VARIANT = IntProperty.of("variant", 1, 3);
    private static final VoxelShape SHAPE = Block.createCuboidShape(4, 0, 4, 12, 9, 12);

    public MycenaBlueBlock(Settings settings) {
        super(settings);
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
    public BlockState getPlacementState(ItemPlacementContext context) {
        return getDefaultState().with(VARIANT, 1 + (int) Math.floorMod(MathHelper.hashCode(context.getBlockPos()), 3L));
    }

    @Override
    protected VoxelShape shape() {
        return SHAPE;
    }
}
