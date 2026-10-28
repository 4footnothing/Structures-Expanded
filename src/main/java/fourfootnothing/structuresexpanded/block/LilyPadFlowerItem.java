package fourfootnothing.structuresexpanded.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

// A flower that only goes on a lily pad: using it on one turns the pad into the flowering pad block. Anywhere else it does nothing.
public class LilyPadFlowerItem extends BlockItem {

    public LilyPadFlowerItem(Block block, Settings settings) {
        super(block, settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        World world = context.getWorld();
        BlockPos pos = context.getBlockPos();
        if (!world.getBlockState(pos).isOf(Blocks.LILY_PAD)) {
            return ActionResult.PASS;
        }
        if (!world.isClient()) {
            BlockState state = getBlock().getDefaultState();
            world.setBlockState(pos, state);
            world.emitGameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Emitter.of(context.getPlayer(), state));
            BlockSoundGroup sounds = state.getSoundGroup();
            world.playSound(null, pos, sounds.getPlaceSound(), SoundCategory.BLOCKS, (sounds.getVolume() + 1.0F) / 2.0F, sounds.getPitch() * 0.8F);
            context.getStack().decrementUnlessCreative(1, context.getPlayer());
        }
        return ActionResult.SUCCESS;
    }
}
