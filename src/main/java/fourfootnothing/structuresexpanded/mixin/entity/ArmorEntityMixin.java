package fourfootnothing.structuresexpanded.mixin.entity;

import net.minecraft.entity.decoration.ArmorStandEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ArmorStandEntity.class)
public abstract class ArmorEntityMixin {

    // Splash potions don't affect Copperca's orbs.
    @Inject(method = "isAffectedBySplashPotions", at = @At("HEAD"), cancellable = true)
    private void copperca$isAffectedBySplashPotions(CallbackInfoReturnable<Boolean> cir) {
        if (((ArmorStandEntity) (Object) this).getCommandTags().contains("copperca_orbit_block")) {
            cir.setReturnValue(false);
        }
    }
}
