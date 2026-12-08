package fourfootnothing.structuresexpanded.boss;

import com.mojang.serialization.MapCodec;
import fourfootnothing.structuresexpanded.structure.ModStructureTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.processor.StructureProcessor;
import net.minecraft.structure.processor.StructureProcessorType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldView;

// A structure rebuild (StructureRebuild): a block entity still standing is left as it is (looted stays looted), a mined container / lectern / jukebox comes back empty.
public class RebuildContainersProcessor extends StructureProcessor {

    public static final RebuildContainersProcessor INSTANCE = new RebuildContainersProcessor();
    public static final MapCodec<RebuildContainersProcessor> CODEC = MapCodec.unit(INSTANCE);

    @Override
    public StructureTemplate.StructureBlockInfo process(WorldView world, BlockPos pos, BlockPos pivot, StructureTemplate.StructureBlockInfo original,
            StructureTemplate.StructureBlockInfo current, StructurePlacementData data) {
        NbtCompound nbt = current.nbt();
        if (nbt == null) {
            return current;
        }
        if (world.getBlockState(current.pos()).isOf(current.state().getBlock())) {
            return null; // still standing (chest, lectern, sign, jukebox...): placing it again would reset what players did to it
        }
        NbtCompound empty = nbt.copy();
        empty.remove("LootTable");
        empty.remove("LootTableSeed");
        empty.remove("Items");
        empty.remove("item"); // decorated pots
        empty.remove("Book"); // lecterns
        empty.remove("RecordItem"); // jukeboxes
        return new StructureTemplate.StructureBlockInfo(current.pos(), current.state(), empty);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructureTypes.REBUILD_CONTAINERS;
    }
}
