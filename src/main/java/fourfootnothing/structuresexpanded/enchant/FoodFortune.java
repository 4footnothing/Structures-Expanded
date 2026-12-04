package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.advancement.CropHarvest;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.minecraft.block.BlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradedItem;
import net.minecraft.village.VillagerProfession;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Food Fortune (hoes, I-III; enchantment/food_fortune.json, not with Replant): a grown crop (CropHarvest.crop) broken with the hoe drops
// 2x / 3x / 5x what it would, crops and seeds alike, Fortune's extra included. I: a rare master farmer trade; II and III only by merging.
public final class FoodFortune {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("food_fortune"));
    private static final int[] TIMES = {1, 2, 3, 5}; // by level
    private static final float TRADE_CHANCE = 0.05F; // of the master pool's picks

    private FoodFortune() {
    }

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            BlockState state = context.get(LootContextParameters.BLOCK_STATE);
            ItemStack tool = context.get(LootContextParameters.TOOL);
            int level = state == null || tool == null || !tool.isIn(ItemTags.HOES) || CropHarvest.crop(state) == null ? 0 : EnchantLevels.level(tool, KEY);
            if (level <= 0) {
                return;
            }
            List<ItemStack> more = new ArrayList<>();
            for (ItemStack stack : drops) {
                for (int count = stack.getCount() * TIMES[Math.min(level, TIMES.length - 1)]; count > 0; count -= stack.getMaxCount()) {
                    more.add(stack.copyWithCount(Math.min(count, stack.getMaxCount())));
                }
            }
            drops.clear();
            drops.addAll(more);
        });
        TradeOfferHelper.registerVillagerOffers(VillagerProfession.FARMER, 5, factories -> factories.add((entity, random) -> {
            if (random.nextFloat() >= TRADE_CHANCE) {
                return null;
            }
            var enchantment = entity.getWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(KEY);
            return enchantment.map(entry -> new TradeOffer(new TradedItem(Items.EMERALD, 24 + random.nextInt(17)), Optional.of(new TradedItem(Items.BOOK)),
                    EnchantmentHelper.getEnchantedBookWith(new EnchantmentLevelEntry(entry, 1)), 1, 30, 0.2F)).orElse(null);
        }));
    }
}
