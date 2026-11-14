package fourfootnothing.structuresexpanded.structure;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Blocks;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.processor.StructureProcessor;
import net.minecraft.structure.processor.StructureProcessorType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.WorldView;
import net.minecraft.world.biome.BiomeKeys;

// Plains ruins: their oak leaves become birch leaves in the birch forests.
public class BirchLeavesProcessor extends StructureProcessor {

    public static final MapCodec<BirchLeavesProcessor> CODEC = MapCodec.unit(new BirchLeavesProcessor());

    // biome read from the generator at the piece position: the same answer in every chunk, so a ruin is never half and half
    @Override
    public StructureTemplate.StructureBlockInfo process(WorldView world, BlockPos pos, BlockPos pivot, StructureTemplate.StructureBlockInfo original,
            StructureTemplate.StructureBlockInfo current, StructurePlacementData data) {
        if (!current.state().isOf(Blocks.OAK_LEAVES) || !(world instanceof ServerWorldAccess access)) {
            return current;
        }
        var chunks = access.toServerWorld().getChunkManager();
        var biome = chunks.getChunkGenerator().getBiomeSource().getBiome(pivot.getX() >> 2, pivot.getY() >> 2, pivot.getZ() >> 2, chunks.getNoiseConfig().getMultiNoiseSampler());
        return biome.matchesKey(BiomeKeys.BIRCH_FOREST) || biome.matchesKey(BiomeKeys.OLD_GROWTH_BIRCH_FOREST)
                ? new StructureTemplate.StructureBlockInfo(current.pos(), Blocks.BIRCH_LEAVES.getStateWithProperties(current.state()), current.nbt())
                : current;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructureTypes.BIRCH_LEAVES;
    }
}
