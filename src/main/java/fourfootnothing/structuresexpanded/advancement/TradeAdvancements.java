package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.village.TradeOffer;

// Dumb Deal (trade/dumb_deal, criterion "impossible"): a trade paid at the highest price it can ask, its first price item at a full
// stack (vanilla never raises a price past that). Delicious Deal (trade/delicious_deal): one paid at the lowest, a single item where the trade
// asks more before discounts. Bulk Buy (trade/bulk_buy): the trade that leaves a villager with nothing left to
// sell. Called for every trade (MerchantEntityMixin).
public class TradeAdvancements {

    public static void onTrade(MerchantEntity merchant, TradeOffer offer) {
        ItemStack price = offer.getDisplayedFirstBuyItem();
        if (merchant.getCustomer() instanceof ServerPlayerEntity player && price.getMaxCount() > 1 && price.getCount() >= price.getMaxCount()) {
            ScoutParties.grant(player, "trade/dumb_deal", "trade");
        }
        if (merchant.getCustomer() instanceof ServerPlayerEntity player && price.getCount() == 1 && offer.getOriginalFirstBuyItem().getCount() > 1) {
            ScoutParties.grant(player, "trade/delicious_deal", "trade");
        }
        if (merchant instanceof VillagerEntity && merchant.getCustomer() instanceof ServerPlayerEntity player
                && merchant.getOffers().stream().allMatch(TradeOffer::isDisabled)) {
            ScoutParties.grant(player, "trade/bulk_buy", "trade");
        }
    }
}
