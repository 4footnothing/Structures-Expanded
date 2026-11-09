package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.block.ModBlocks;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.gen.structure.Structure;

// Husks dying inside the Husk's Hold drop 0-2 cerami (desert / mesa ruin chests have theirs in loot_table/chests/ruin_*).
public class CeramiDrops {

    private static final RegistryKey<Structure> HUSKS_HOLD = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("outpost/husks_hold"));

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (context.get(LootContextParameters.THIS_ENTITY) instanceof HuskEntity husk && husk.getWorld().isChunkLoaded(husk.getBlockPos())
                    && context.getWorld().getStructureAccessor().getStructureContaining(husk.getBlockPos(), entry -> entry.matchesKey(HUSKS_HOLD)).hasChildren()) {
                int count = context.getRandom().nextInt(3);
                if (count > 0) {
                    drops.add(new ItemStack(ModBlocks.CERAMI, count));
                }
            }
        });
    }
}
