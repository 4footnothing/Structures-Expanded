package fourfootnothing.structuresexpanded.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.TranslucentBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

// The boss arenas' ice and snow (the Pupil's and the Illusioner's ice circles, slice snow, spikes, walls, platforms): drawn like the vanilla
// block but letting all light through. Thousands of light-blocking blocks set high over open ground made the client relight every column
// under them on its render thread (the Illusioner's arena spreading: 2s at 28 FPS); these change no light at all.
public class ArenaIceBlock extends TranslucentBlock {

    public static final MapCodec<ArenaIceBlock> CODEC = createCodec(ArenaIceBlock::new);

    public ArenaIceBlock(Settings settings) {
        super(settings);
    }

    @Override
    public MapCodec<? extends ArenaIceBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected int getOpacity(BlockState state) {
        return 0;
    }

    // No mob spawns on the arenas (packed / blue ice and snow allow them in vanilla).
    static Boolean noSpawns(BlockState state, BlockView world, BlockPos pos, EntityType<?> type) {
        return false;
    }

    // The arena copy of vanilla ice, packed ice, blue ice or a snow block (anything else as it is).
    public static BlockState of(BlockState state) {
        return state.isOf(Blocks.PACKED_ICE) ? ModBlocks.ARENA_PACKED_ICE.getDefaultState() : state.isOf(Blocks.BLUE_ICE) ? ModBlocks.ARENA_BLUE_ICE.getDefaultState()
                : state.isOf(Blocks.ICE) ? ModBlocks.ARENA_ICE.getDefaultState() : state.isOf(Blocks.SNOW_BLOCK) ? ModBlocks.ARENA_SNOW.getDefaultState() : state;
    }
}
