package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradedItem;
import net.minecraft.village.VillagerProfession;

import java.util.Optional;

// Limitless (anything enchantable, I only; a rare master librarian trade, nowhere else): the anvil never says Too Expensive for an item or book
// that has it, costs still climbing as in vanilla (AnvilLimitlessMixin, client: AnvilScreenMixin). Putting it on costs 40 levels flat, even on
// an item already Too Expensive.
public final class Limitless {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("limitless"));
    public static final int APPLY_COST = 40;
    private static final float TRADE_CHANCE = 0.08F; // of the master pool's picks: about 1 master librarian in 20

    private Limitless() {
    }

    public static void register() {
        TradeOfferHelper.registerVillagerOffers(VillagerProfession.LIBRARIAN, 5, factories -> factories.add((entity, random) -> {
            if (random.nextFloat() >= TRADE_CHANCE) {
                return null;
            }
            var enchantment = entity.getWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(KEY);
            return enchantment.map(entry -> new TradeOffer(new TradedItem(Items.EMERALD, 48 + random.nextInt(17)), Optional.of(new TradedItem(Items.BOOK)),
                    EnchantmentHelper.getEnchantedBookWith(new EnchantmentLevelEntry(entry, 1)), 1, 30, 0.2F)).orElse(null);
        }));
    }

    // On the item, or stored in the book.
    public static boolean has(ItemStack stack) {
        return EnchantmentHelper.getEnchantments(stack).getEnchantments().stream().anyMatch(entry -> entry.matchesKey(KEY));
    }

    // An anvil job with no cap: the left item has it, or the right one puts it on.
    public static boolean uncapped(ItemStack left, ItemStack right) {
        return has(left) || has(right);
    }

    // This anvil job puts Limitless on (40 levels flat).
    public static boolean applying(ItemStack left, ItemStack right) {
        return !has(left) && has(right);
    }
}
