package fourfootnothing.structuresexpanded.block;

import net.minecraft.block.BlockState;
import net.minecraft.block.FlowerbedBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;

// Mycena blue: 1-4 glowing mushrooms in one block (pink petals' stacking, light like sea pickles), on any solid floor.
public class MycenaBlock extends FlowerbedBlock {

    public MycenaBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
        return floor.isSideSolidFullSquare(world, pos, Direction.UP);
    }
}
