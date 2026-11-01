package fourfootnothing.structuresexpanded.block;

import net.minecraft.block.Block;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.PlaceableOnWaterItem;
import net.minecraft.util.ActionResult;

// Placed on water like a lily pad; using it on a bunch adds a pad (the vanilla water item ignores clicks on blocks).
public class LilyPadBunchItem extends PlaceableOnWaterItem {

    public LilyPadBunchItem(Block block, Settings settings) {
        super(block, settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        return context.getWorld().getBlockState(context.getBlockPos()).isOf(getBlock()) ? place(new ItemPlacementContext(context)) : super.useOnBlock(context);
    }
}
