package fourfootnothing.structuresexpanded.enchant;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.RegistryKeys;

// Looting on the extra drops we add to vanilla mobs (MODIFY_DROPS): each level adds the base chance again (Fireball's 1% + 1% a level),
// and a counted drop gets 0-1 more per level, like vanilla's own looting bonus.
public final class LootingDrops {

    private LootingDrops() {
    }

    // Looting level of the player who made the kill, 0 for any other killer.
    public static int level(LootContext context) {
        return context.get(LootContextParameters.ATTACKING_ENTITY) instanceof PlayerEntity player ? EnchantmentHelper.getEquipmentLevel(
                context.getWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), player) : 0;
    }

    public static boolean roll(LootContext context, float chance) {
        return context.getRandom().nextFloat() < chance * (1 + level(context));
    }

    public static int extra(LootContext context) {
        return context.getRandom().nextInt(level(context) + 1);
    }
}
