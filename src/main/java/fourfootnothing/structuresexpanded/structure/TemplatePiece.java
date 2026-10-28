package fourfootnothing.structuresexpanded.structure;

import net.minecraft.block.Block;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.structure.SimpleStructurePiece;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.structure.processor.BlockIgnoreStructureProcessor;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;

// One template, rotated, its air left out (the space around it is shaped by another piece, see LushCavernPiece).
public class TemplatePiece extends SimpleStructurePiece {

    public TemplatePiece(StructureTemplateManager manager, Identifier template, BlockPos pos, BlockRotation rotation) {
        super(ModStructureTypes.TEMPLATE_PIECE, 0, manager, template, template.toString(), placement(rotation), pos);
    }

    public TemplatePiece(StructureTemplateManager manager, NbtCompound nbt) {
        super(ModStructureTypes.TEMPLATE_PIECE, nbt, manager, id -> placement(BlockRotation.valueOf(nbt.getString("Rot", BlockRotation.NONE.name()))));
    }

    public static StructurePlacementData placement(BlockRotation rotation) {
        return new StructurePlacementData().setRotation(rotation).addProcessor(BlockIgnoreStructureProcessor.IGNORE_AIR);
    }

    @Override
    protected void writeNbt(StructureContext context, NbtCompound nbt) {
        super.writeNbt(context, nbt);
        nbt.putString("Rot", placementData.getRotation().name());
    }

    // Own placement data per chunk: the shared one's bounding box (which also picks the entities to spawn) could be overwritten
    // when two chunks of the piece generate at the same time.
    @Override
    public void generate(StructureWorldAccess world, StructureAccessor structureAccessor, ChunkGenerator chunkGenerator, Random random,
                         BlockBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        template.place(world, pos, pivot, placement(placementData.getRotation()).setBoundingBox(chunkBox), random, Block.NOTIFY_LISTENERS);
    }

    @Override
    protected void handleMetadata(String metadata, BlockPos pos, ServerWorldAccess world, Random random, BlockBox boundingBox) {
    }
}
