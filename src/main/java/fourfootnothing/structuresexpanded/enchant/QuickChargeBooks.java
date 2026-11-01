package fourfootnothing.structuresexpanded.enchant;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.mob.RavagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.loot.context.LootContextParameters;

// Quick Charge above vanilla's III: a pillager riding a ravager, killed by a player, drops a IV book 20% of the time. Two IVs make V on
// an anvil (UnlockedLevels). IV loads a crossbow in 0.25 s, V at once.
public class QuickChargeBooks {

    public static final int DROPPED = 4, MAX = 5;
    private static final float DROP_CHANCE = 0.2F;

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (context.get(LootContextParameters.THIS_ENTITY) instanceof PillagerEntity pillager && pillager.getVehicle() instanceof RavagerEntity
                    && context.get(LootContextParameters.ATTACKING_ENTITY) instanceof PlayerEntity && context.getRandom().nextFloat() < DROP_CHANCE) {
                drops.add(LevelFiveBooks.book(context.getWorld().getRegistryManager(), Enchantments.QUICK_CHARGE, DROPPED));
            }
        });
    }
}
