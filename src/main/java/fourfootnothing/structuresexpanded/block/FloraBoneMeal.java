package fourfootnothing.structuresexpanded.block;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldEvents;

// Bone meal by hand: tall grass grows into thick grass and tall dry grass into thick dry grass (both need the block above free),
// a lily pad gets a random lily pad flower (water hyacinths, white / red water lily). Dispensers and Fertiliser boots don't do this.
public class FloraBoneMeal {

    private static final Block[] LILY_FLOWERS = {ModBlocks.EICHHORNIA, ModBlocks.WATER_LILY, ModBlocks.RED_WATER_LILY};

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            ItemStack stack = player.getStackInHand(hand);
            BlockPos pos = hit.getBlockPos();
            BlockState state = world.getBlockState(pos);
            if (!stack.isOf(Items.BONE_MEAL) || !player.canModifyBlocks() || !grow(world, pos, state)) { // adventure / spectator: vanilla's check comes after this event
                return ActionResult.PASS;
            }
            stack.decrementUnlessCreative(1, player);
            return ActionResult.SUCCESS;
        });
    }

    private static boolean grow(World world, BlockPos pos, BlockState state) {
        BlockState grown;
        if (state.isOf(Blocks.TALL_GRASS)) {
            BlockPos bottom = state.get(TallPlantBlock.HALF) == DoubleBlockHalf.UPPER ? pos.down() : pos;
            if (!ThickGrassBlock.growOver(world, bottom)) {
                return false;
            }
            if (!world.isClient()) {
                world.syncWorldEvent(WorldEvents.BONE_MEAL_USED, bottom, 15);
            }
            return true;
        } else if (state.isOf(Blocks.TALL_DRY_GRASS) && world.isAir(pos.up())) {
            grown = ModBlocks.THICK_DRY_GRASS.getDefaultState();
        } else if (state.isOf(Blocks.LILY_PAD)) {
            grown = LILY_FLOWERS[world.getRandom().nextInt(LILY_FLOWERS.length)].getDefaultState();
        } else {
            return false;
        }
        if (!grown.canPlaceAt(world, pos)) {
            return false;
        }
        if (!world.isClient()) {
            if (grown.getBlock() instanceof TallPlantBlock) {
                TallPlantBlock.placeAt(world, grown, pos, Block.NOTIFY_ALL);
            } else {
                world.setBlockState(pos, grown, Block.NOTIFY_ALL);
            }
            world.syncWorldEvent(WorldEvents.BONE_MEAL_USED, pos, 15);
        }
        return true;
    }
}
