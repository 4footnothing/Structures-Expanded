package fourfootnothing.structuresexpanded.structure;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.FlowerbedBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;

// Anthracophyllum (brown or yellow, mixed) on and around a fallen log structure, a handful of bunches a log. Each chunk does its part of the log.
public final class LogMushrooms {

    private static final int REACH = 2, MAX_STEP = 4; // the ground has to stay this close to the log
    private static final float ON_LOG = 0.3F, AROUND = 0.06F;

    public static void grow(StructureWorldAccess world, Random random, BlockBox chunk, BlockBox log) {
        if (!world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_PLANTS)) {
            return;
        }
        for (int x = Math.max(chunk.getMinX(), log.getMinX() - REACH); x <= Math.min(chunk.getMaxX(), log.getMaxX() + REACH); x++) {
            for (int z = Math.max(chunk.getMinZ(), log.getMinZ() - REACH); z <= Math.min(chunk.getMaxZ(), log.getMaxZ() + REACH); z++) {
                BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
                if (random.nextFloat() < (world.getBlockState(top.down()).isIn(BlockTags.LOGS) ? ON_LOG : AROUND)) {
                    BlockState mushroom = (random.nextBoolean() ? ModBlocks.ANTHRACOPHYLLUM_BROWN : ModBlocks.ANTHRACOPHYLLUM_YELLOW).getDefaultState().with(FlowerbedBlock.FLOWER_AMOUNT, 1 + random.nextInt(4))
                            .with(FlowerbedBlock.HORIZONTAL_FACING, Direction.Type.HORIZONTAL.random(random));
                    if (world.isAir(top) && mushroom.canPlaceAt(world, top) && Math.abs(top.getY() - log.getMinY()) <= MAX_STEP) {
                        world.setBlockState(top, mushroom, Block.NOTIFY_LISTENERS);
                    }
                }
            }
        }
    }
}
