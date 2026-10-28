package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.effect.Negotiator;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.village.TradeOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VillagerEntity.class)
public abstract class VillagerEntityMixin {

    // Negotiator: on top of reputation and Hero of the Village (special prices are reset when the trade screen closes).
    @Inject(method = "prepareOffersFor", at = @At("TAIL"))
    private void structuresexpanded$negotiator(PlayerEntity player, CallbackInfo ci) {
        for (TradeOffer offer : ((VillagerEntity) (Object) this).getOffers()) {
            Negotiator.discount(player, offer);
        }
    }
}
