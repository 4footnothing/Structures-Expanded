package fourfootnothing.structuresexpanded.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

    // Effects that last forever (Insomniac, Rower, Everlasting Swiftness, helmets, Support...) only show in the inventory, not the
    // top-right corner. Harmful ones (Degradation in the temple) still show.
    @WrapOperation(method = "renderStatusEffectOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/effect/StatusEffectInstance;shouldShowIcon()Z"))
    private boolean structuresexpanded$hideForever(StatusEffectInstance effect, Operation<Boolean> original) {
        return original.call(effect) && !(effect.isInfinite() && effect.getEffectType().value().getCategory() != StatusEffectCategory.HARMFUL);
    }
}
