package fourfootnothing.structuresexpanded.enchant;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;

import java.util.List;

// Level V enchanted books (one above vanilla's max), plus Feather Falling VI (Illagossa). Normal enchanted book look; only obtainable as mob drops (or creative).
public class LevelFiveBooks {

    public static final int LEVEL = 5;
    public static final int FEATHER_FALLING_SIX = 6;
    public static final List<RegistryKey<Enchantment>> ENCHANTMENTS = List.of(
            Enchantments.PROTECTION, Enchantments.BLAST_PROTECTION, Enchantments.PROJECTILE_PROTECTION,
            Enchantments.FIRE_PROTECTION, Enchantments.FEATHER_FALLING);

    public static ItemStack create(RegistryWrapper.WrapperLookup registries, RegistryKey<Enchantment> enchantment) {
        return book(registries, enchantment, LEVEL);
    }

    // Creative: each level V book sits right after vanilla's level IV book in the Ingredients tab.
    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> {
            RegistryWrapper.WrapperLookup registries = entries.getContext().lookup();
            for (RegistryKey<Enchantment> enchantment : ENCHANTMENTS) {
                entries.addAfter(book(registries, enchantment, LEVEL - 1), create(registries, enchantment));
            }
            entries.addAfter(create(registries, Enchantments.FEATHER_FALLING), book(registries, Enchantments.FEATHER_FALLING, FEATHER_FALLING_SIX));
            entries.addAfter(book(registries, Enchantments.DEPTH_STRIDER, 3), book(registries, Enchantments.DEPTH_STRIDER, 4), book(registries, Enchantments.DEPTH_STRIDER, 10));
            entries.addAfter(book(registries, Enchantments.QUICK_CHARGE, 3), book(registries, Enchantments.QUICK_CHARGE, QuickChargeBooks.DROPPED), book(registries, Enchantments.QUICK_CHARGE, QuickChargeBooks.MAX));
        });
    }

    public static ItemStack book(RegistryWrapper.WrapperLookup registries, RegistryKey<Enchantment> enchantment, int level) {
        return EnchantmentHelper.getEnchantedBookWith(new EnchantmentLevelEntry(registries.getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(enchantment), level));
    }
}
