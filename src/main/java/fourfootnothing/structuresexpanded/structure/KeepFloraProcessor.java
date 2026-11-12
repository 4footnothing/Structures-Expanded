package fourfootnothing.structuresexpanded.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
// next chunk). Its air now leaves trees and plants alone, except in his open arena (temple_arena). Homes use it too, for crowns over their yards.
public class KeepFloraProcessor extends StructureProcessor {

    // trees_only: just logs and leaves stay (homes: grass and flowers a neighbouring chunk grew would end up indoors or floating)
    public static final MapCodec<KeepFloraProcessor> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("temple_arena", false).forGetter(p -> p.templeArena),
            Codec.BOOL.optionalFieldOf("trees_only", false).forGetter(p -> p.treesOnly)
    ).apply(instance, KeepFloraProcessor::new));
    private final boolean templeArena, treesOnly;

    private KeepFloraProcessor(boolean templeArena, boolean treesOnly) {
        this.templeArena = templeArena;
        this.treesOnly = treesOnly;
    }

    @Override
    public StructureTemplate.StructureBlockInfo process(WorldView world, BlockPos pos, BlockPos pivot, StructureTemplate.StructureBlockInfo original,
            StructureTemplate.StructureBlockInfo current, StructurePlacementData data) {
        boolean keep = current.state().isAir() && !(this.templeArena && StructureClearance.inTempleArena(original.pos())) && isFlora(world.getBlockState(current.pos()), this.treesOnly);
        return keep ? null : current;
    }

    // Water counts as replaceable by trees, but the temple's air should still clear it.
    private static boolean isFlora(BlockState state, boolean treesOnly) {
        if (treesOnly) {
            return state.isIn(BlockTags.LOGS) || state.isIn(BlockTags.LEAVES);
        }
        return (state.isIn(BlockTags.LOGS) || state.isIn(BlockTags.REPLACEABLE_BY_TREES) || state.isOf(Blocks.COCOA) || state.isOf(Blocks.BAMBOO))
                && state.getFluidState().isEmpty();
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructureTypes.KEEP_FLORA;
    }
}
