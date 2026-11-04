package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.effect.GoldenTouch;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.projectile.thrown.SplashPotionEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SplashPotionEntity.class)
public abstract class SplashPotionEntityMixin {

    // Splash Golden Touch lasts a tenth of the drunk potion's time.
    @WrapOperation(method = "spawnAreaEffectCloud", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/effect/StatusEffectInstance;mapDuration(Lit/unimi/dsi/fastutil/ints/Int2IntFunction;)I"))
    private int structuresexpanded$goldenTouchSplash(StatusEffectInstance effect, Int2IntFunction mapper, Operation<Integer> original) {
        return GoldenTouch.thrownTicks(effect, original.call(effect, mapper), 0.1F);
    }
}
