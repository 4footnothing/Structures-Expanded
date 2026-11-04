package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.effect.GoldenTouch;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.projectile.ArrowEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(ArrowEntity.class)
public abstract class ArrowEntityMixin {

    @Unique
    private static final float GOLDEN_TOUCH = 0.8F; // vanilla gives an eighth, Golden Touch arrows a tenth

    // Golden Touch arrows last a tenth of the drunk potion's time.
    @WrapOperation(method = "onHit", at = @At(value = "INVOKE", target = "Lnet/minecraft/component/type/PotionContentsComponent;forEachEffect(Ljava/util/function/Consumer;F)V"))
    private void structuresexpanded$goldenTouchArrow(PotionContentsComponent contents, Consumer<StatusEffectInstance> apply, float scale, Operation<Void> original) {
        original.call(contents, (Consumer<StatusEffectInstance>) effect -> apply.accept(GoldenTouch.thrown(effect, GOLDEN_TOUCH)), scale);
    }
}
