package fourfootnothing.structuresexpanded.block;

import net.minecraft.block.BlockState;
import net.minecraft.block.FlowerbedBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;

// 1-4 small mushrooms in one block: pink petals' stacking, on anything with a solid top (cave floors, fallen logs).
public class AnthracophyllumBlock extends FlowerbedBlock {

    public AnthracophyllumBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
        return floor.isSideSolidFullSquare(world, pos, Direction.UP);
    }
}
