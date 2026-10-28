package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.village.TradeOffer;

// Dumb Deal (trade/dumb_deal, criterion "impossible"): a trade paid at the highest price it can ask, its first price item at a full
// stack (vanilla never raises a price past that). Called for every trade (MerchantEntityMixin).
public class TradeAdvancements {

    public static void onTrade(MerchantEntity merchant, TradeOffer offer) {
        ItemStack price = offer.getDisplayedFirstBuyItem();
        if (merchant.getCustomer() instanceof ServerPlayerEntity player && price.getMaxCount() > 1 && price.getCount() >= price.getMaxCount()) {
            ScoutParties.grant(player, "trade/dumb_deal", "trade");
        }
    }
}
