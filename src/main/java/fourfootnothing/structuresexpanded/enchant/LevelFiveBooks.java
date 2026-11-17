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
import net.minecraft.util.math.random.Random;

import java.util.List;

// Level V enchanted books (one above vanilla's max), plus Feather Falling VI (Illagossa). Normal enchanted book look; mob drops, and Projectile
// Protection / Feather Falling V from two IV books on an anvil (UnlockedLevels) or now and then from a full-power enchanting table.
public class LevelFiveBooks {

    public static final int LEVEL = 5;
    public static final int FEATHER_FALLING_SIX = 6;
    public static final int TABLE_LEVEL = 30;
    public static final float TABLE_CHANCE = 0.1F; // of the IVs a level 30 table rolls
    private static final List<RegistryKey<Enchantment>> FROM_TABLE = List.of(Enchantments.PROJECTILE_PROTECTION, Enchantments.FEATHER_FALLING);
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
            entries.addAfter(book(registries, Enchantments.DEPTH_STRIDER, 3), book(registries, Enchantments.DEPTH_STRIDER, 4), book(registries, Enchantments.DEPTH_STRIDER, 5));
            entries.addAfter(book(registries, Enchantments.QUICK_CHARGE, 3), book(registries, Enchantments.QUICK_CHARGE, QuickChargeBooks.DROPPED), book(registries, Enchantments.QUICK_CHARGE, QuickChargeBooks.MAX));
        });
    }

    // A level 30 enchanting table's roll (EnchantmentScreenHandlerMixin): each Projectile Protection / Feather Falling IV becomes V at TABLE_CHANCE.
    // The table seeds its random before each roll, so the preview and the enchantment you get agree.
    public static List<EnchantmentLevelEntry> tableRoll(List<EnchantmentLevelEntry> entries, int level, Random random) {
        if (level < TABLE_LEVEL) {
            return entries;
        }
        for (int i = 0; i < entries.size(); i++) {
            EnchantmentLevelEntry entry = entries.get(i);
            if (entry.level() == LEVEL - 1 && FROM_TABLE.stream().anyMatch(entry.enchantment()::matchesKey) && random.nextFloat() < TABLE_CHANCE) {
                entries.set(i, new EnchantmentLevelEntry(entry.enchantment(), LEVEL));
            }
        }
        return entries;
    }

    public static ItemStack book(RegistryWrapper.WrapperLookup registries, RegistryKey<Enchantment> enchantment, int level) {
        return EnchantmentHelper.getEnchantedBookWith(new EnchantmentLevelEntry(registries.getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(enchantment), level));
    }
}
