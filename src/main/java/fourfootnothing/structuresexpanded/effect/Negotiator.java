package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.potion.ModPotions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradedItem;

import java.util.Optional;

// Negotiator (5:00 potion, only from wandering traders: 3 emerald blocks + 3 gold ingots, 3 per trader, in the special-items pool):
// every villager trade's first cost is 25% lower (VillagerEntityMixin, like Hero of the Village), armour and held items shimmer
// emerald (client CopperGlint) and green bone-meal sparkles float around the player.
public class Negotiator {

    private static final float DISCOUNT = 0.25F;
    private static final int SPARKLE_INTERVAL = 5;

    public static void register() {
        TradeOfferHelper.registerWanderingTraderOffers(builder -> builder.addOffersToPool(TradeOfferHelper.WanderingTraderOffersBuilder.SELL_SPECIAL_ITEMS_POOL,
                (entity, random) -> offer()));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % SPARKLE_INTERVAL != 0) {
                return;
            }
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                if (!player.isSpectator() && player.hasStatusEffect(ModEffects.NEGOTIATOR)) {
                    CoppercaDisplays.particle(player.getWorld(), ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getBodyY(0.5), player.getZ(), 2, 0.4, 0.6, 0.4, 0);
                }
            }
        });
    }

    // The trader's offer (also Lancaster's sure one).
    public static TradeOffer offer() {
        return new TradeOffer(new TradedItem(Items.EMERALD_BLOCK, 3), Optional.of(new TradedItem(Items.GOLD_INGOT, 3)),
                PotionContentsComponent.createStack(Items.POTION, ModPotions.NEGOTIATOR), 3, 1, 0.05F);
    }

    public static boolean isPotion(ItemStack stack) {
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        return contents != null && contents.matches(ModPotions.NEGOTIATOR);
    }

    // Called for each offer when a Negotiator player opens a villager's trades.
    public static void discount(PlayerEntity player, TradeOffer offer) {
        if (player.hasStatusEffect(ModEffects.NEGOTIATOR)) {
            offer.increaseSpecialPrice(-Math.max((int) Math.floor(offer.getOriginalFirstBuyItem().getCount() * DISCOUNT), 1));
        }
    }
}
