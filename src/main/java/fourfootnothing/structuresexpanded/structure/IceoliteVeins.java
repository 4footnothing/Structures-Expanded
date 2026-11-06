package fourfootnothing.structuresexpanded.structure;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;

// Iceolite ore round an ice spire (FlatLandStructure.postPlace): VEINS veins of 3-7 ore within 8 blocks of the spire's outline, at y 0-30,
// only into stone and deepslate kinds. The veins come from the spire's own position, so every chunk agrees on them (each places its share).
final class IceoliteVeins {

    private static final int VEINS = 10, AROUND = 8, MIN_Y = 0, MAX_Y = 30, MIN_SIZE = 3, MAX_SIZE = 7;
    private static final int FLAGS = Block.NOTIFY_LISTENERS;

    static void place(StructureWorldAccess world, BlockBox chunk, BlockBox spire) {
        Random random = Random.create(BlockPos.asLong(spire.getMinX(), spire.getMinY(), spire.getMinZ()) ^ 0x1CE011EL);
        BlockBox area = new BlockBox(spire.getMinX() - AROUND, Math.max(MIN_Y, world.getBottomY()), spire.getMinZ() - AROUND,
                spire.getMaxX() + AROUND, MAX_Y, spire.getMaxZ() + AROUND);
        BlockState ore = ModBlocks.ICEOLITE_ORE.getDefaultState();
        for (int vein = 0; vein < VEINS; vein++) {
            BlockPos.Mutable pos = new BlockPos.Mutable(
                    area.getMinX() + random.nextInt(area.getBlockCountX()), area.getMinY() + random.nextInt(area.getBlockCountY()), area.getMinZ() + random.nextInt(area.getBlockCountZ()));
            int size = MIN_SIZE + random.nextInt(MAX_SIZE - MIN_SIZE + 1);
            for (int i = 0; i < size; i++) {
                if (chunk.contains(pos) && area.contains(pos)) {
                    BlockState state = world.getBlockState(pos);
                    if (state.isIn(BlockTags.STONE_ORE_REPLACEABLES) || state.isIn(BlockTags.DEEPSLATE_ORE_REPLACEABLES)) {
                        world.setBlockState(pos, ore, FLAGS);
                    }
                }
                pos.move(Direction.random(random)); // the vein wanders one block a step (its shape doesn't depend on the chunk)
            }
        }
    }
}
