package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.WanderingTraderEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;

// Bad Dealer (1 hour, Lancaster's death): villagers and wandering traders shake their heads and refuse to trade.
// Milk can't clear it (LivingEntityMixin puts it back after clearStatusEffects). Trying anyway gives No Deal (trade/no_deal).
public class BadDealer {

    public static final int DURATION = 20 * 60 * 60;

    public static void register() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (!(entity instanceof MerchantEntity merchant) || !player.hasStatusEffect(ModEffects.BAD_DEALER) || player.isSpectator()) {
                return ActionResult.PASS;
            }
            if (!world.isClient() && merchant.getHeadRollingTimeLeft() <= 0) {
                merchant.setHeadRollingTimeLeft(40); // the same head shake as a villager with nothing to sell
                merchant.playSound(merchant instanceof WanderingTraderEntity ? SoundEvents.ENTITY_WANDERING_TRADER_NO : SoundEvents.ENTITY_VILLAGER_NO);
            }
            if (player instanceof ServerPlayerEntity server) {
                ProgressAdvancements.grant(server, "trade/no_deal", "refused");
            }
            return ActionResult.SUCCESS; // checked on both sides, so the trade screen never opens
        });
    }

    public static void curse(PlayerEntity player) {
        player.addStatusEffect(new StatusEffectInstance(ModEffects.BAD_DEALER, DURATION));
    }
}
