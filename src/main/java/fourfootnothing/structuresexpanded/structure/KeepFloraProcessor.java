package fourfootnothing.structuresexpanded.structure;

import com.mojang.serialization.MapCodec;
import fourfootnothing.structuresexpanded.world.StructureClearance;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.processor.StructureProcessor;
import net.minecraft.structure.processor.StructureProcessorType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldView;

// The Copper Temple's templates are real air wherever they aren't solid, and each chunk places its part of the temple on its own turn.
// Trees from a neighbour that got there first were cut along the chunk line (a 1 wide gap where the temple's edge just crosses into the
// next chunk). Its air now leaves trees and plants alone, except in his open arena.
public class KeepFloraProcessor extends StructureProcessor {

    private static final KeepFloraProcessor INSTANCE = new KeepFloraProcessor();
    public static final MapCodec<KeepFloraProcessor> CODEC = MapCodec.unit(() -> INSTANCE);

    @Override
    public StructureTemplate.StructureBlockInfo process(WorldView world, BlockPos pos, BlockPos pivot, StructureTemplate.StructureBlockInfo original,
            StructureTemplate.StructureBlockInfo current, StructurePlacementData data) {
        boolean keep = current.state().isAir() && !StructureClearance.inTempleArena(original.pos()) && isFlora(world.getBlockState(current.pos()));
        return keep ? null : current;
    }

    // Water counts as replaceable by trees, but the temple's air should still clear it.
    private static boolean isFlora(BlockState state) {
        return (state.isIn(BlockTags.LOGS) || state.isIn(BlockTags.REPLACEABLE_BY_TREES) || state.isOf(Blocks.COCOA) || state.isOf(Blocks.BAMBOO))
                && state.getFluidState().isEmpty();
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructureTypes.KEEP_FLORA;
    }
}
