package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameters;

// Every husk drops 0-2 cerami (desert / mesa ruin chests have theirs in loot_table/chests/ruin/ruin_*).
public class CeramiDrops {

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            int count = context.get(LootContextParameters.THIS_ENTITY) instanceof HuskEntity ? context.getRandom().nextInt(3) : 0;
            if (count > 0) {
                drops.add(new ItemStack(ModBlocks.CERAMI, count));
            }
        });
    }
}
