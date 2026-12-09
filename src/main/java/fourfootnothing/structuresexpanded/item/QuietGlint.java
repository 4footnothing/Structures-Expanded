package fourfootnothing.structuresexpanded.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.item.ItemStack;

// Unique gear (the bosses' weapons, Snow Piercer, Mushroom Mover, Nature's Sword, Indiana's Iron, Copper Guard armour) carries enchantments but
// no glint (enchantment_glint_override false). Enchanting it further at an enchanting table, anvil or by /enchant takes the override off, so it glints.
public final class QuietGlint {

    private QuietGlint() {
    }

    // After a table / anvil / /enchant made stack from an item that had the enchantments before.
    public static void enchanted(ItemStack stack, ItemEnchantmentsComponent before) {
        if (Boolean.FALSE.equals(stack.get(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE)) && !before.equals(stack.getEnchantments())) {
            stack.remove(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE);
        }
    }
}
