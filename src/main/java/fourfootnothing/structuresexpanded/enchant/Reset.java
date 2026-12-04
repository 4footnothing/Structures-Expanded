package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradedItem;
import net.minecraft.village.VillagerProfession;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

// Reset (I-V; enchantment/reset.json: goes on nothing, alone on its book: exclusive_set/reset holds every other enchantment). On an anvil
// with an enchanted item it clears the item's prior work cost (repair cost) and is used up, never going onto the item (AnvilResetMixin):
// 100 / 95 / 85 / 70 / 50 levels, past Too Expensive. Two books of one level make the next for 5 / 6 / 9 / 14 levels.
// Enchanting a book: I at a bare table, II from about 6 bookshelves, III at full power (its costs). IV: a rare journeyman librarian trade.
// V: two IVs. The grindstone still refunds only vanilla's amount (from the enchantments, never the levels spent).
public final class Reset {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("reset"));
    private static final int[] COST = {100, 95, 85, 70, 50}, MERGE = {5, 6, 9, 14};
    private static final int TRADE_LEVEL = 4;
    private static final float TRADE_CHANCE = 0.05F; // of the journeyman pool's picks

    public record Job(ItemStack result, int cost) {
    }

    private Reset() {
    }

    public static void register() {
        TradeOfferHelper.registerVillagerOffers(VillagerProfession.LIBRARIAN, 3, factories -> factories.add((entity, random) -> {
            if (random.nextFloat() >= TRADE_CHANCE) {
                return null;
            }
            var enchantment = entity.getWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(KEY);
            return enchantment.map(entry -> new TradeOffer(new TradedItem(Items.EMERALD, 32 + random.nextInt(17)), Optional.of(new TradedItem(Items.BOOK)),
                    EnchantmentHelper.getEnchantedBookWith(new EnchantmentLevelEntry(entry, TRADE_LEVEL)), 1, 10, 0.2F)).orElse(null);
        }));
    }

    // A Reset book's anvil job (right slot), or null: an enchanted item with prior work loses it, or two books of one level merge.
    @Nullable
    public static Job job(ItemStack left, ItemStack right) {
        RegistryEntry<Enchantment> reset = entry(right);
        if (reset == null || !right.isOf(Items.ENCHANTED_BOOK)) {
            return null;
        }
        int level = EnchantmentHelper.getEnchantments(right).getLevel(reset);
        RegistryEntry<Enchantment> leftReset = entry(left);
        if (leftReset != null) {
            if (!left.isOf(Items.ENCHANTED_BOOK) || EnchantmentHelper.getEnchantments(left).getLevel(leftReset) != level || level > MERGE.length) {
                return null;
            }
            ItemStack merged = left.copy();
            EnchantmentHelper.apply(merged, builder -> builder.set(leftReset, level + 1));
            return new Job(merged, MERGE[level - 1]);
        }
        if (left.getCount() != 1 || !EnchantmentHelper.hasEnchantments(left) || left.getOrDefault(DataComponentTypes.REPAIR_COST, 0) == 0) {
            return null;
        }
        ItemStack cleared = left.copy();
        cleared.set(DataComponentTypes.REPAIR_COST, 0);
        return new Job(cleared, COST[Math.min(level, COST.length) - 1]);
    }

    @Nullable
    private static RegistryEntry<Enchantment> entry(ItemStack stack) {
        return EnchantmentHelper.getEnchantments(stack).getEnchantments().stream().filter(entry -> entry.matchesKey(KEY)).findFirst().orElse(null);
    }
}
