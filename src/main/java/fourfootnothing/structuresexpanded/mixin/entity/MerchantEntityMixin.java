package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.advancement.TradeAdvancements;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterBoss;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.WanderingTraderEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.village.TradeOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantEntity.class)
public abstract class MerchantEntityMixin {

    // Dumb Deal: a trade at its highest possible price.
    @Inject(method = "trade", at = @At("TAIL"))
    private void structuresexpanded$dumbDeal(TradeOffer offer, CallbackInfo ci) {
        TradeAdvancements.onTrade((MerchantEntity) (Object) this, offer);
    }

    // Each trade with Lancaster counts towards opening his ship's chests (once per item taken, so shift-clicks count each).
    @Inject(method = "trade", at = @At("TAIL"))
    private void structuresexpanded$lancasterTrade(TradeOffer offer, CallbackInfo ci) {
        MerchantEntity merchant = (MerchantEntity) (Object) this;
        if (LancasterBoss.isLancaster(merchant) && merchant.getWorld() instanceof ServerWorld world) {
            LancasterBoss.onTrade((WanderingTraderEntity) merchant, world, offer);
        }
    }
}
