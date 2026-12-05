package fourfootnothing.structuresexpanded.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.item.GoldenGenesis;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerEntityMixin {

    @Unique
    private static final double SPEED_PER_LEVEL = 0.2; // vanilla Speed's +20% per level

    // Everlasting Swiftness (never-ending Speed) doesn't widen the view: its share is taken out of the speed the FOV is worked out from.
    @WrapOperation(method = "getFovMultiplier", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;getAttributeValue(Lnet/minecraft/registry/entry/RegistryEntry;)D"))
    private double structuresexpanded$everlastingSpeedFov(AbstractClientPlayerEntity player, RegistryEntry<EntityAttribute> attribute, Operation<Double> original) {
        StatusEffectInstance speed = player.getStatusEffect(StatusEffects.SPEED);
        double value = original.call(player, attribute);
        return speed != null && speed.isInfinite() ? value / (1 + SPEED_PER_LEVEL * (speed.getAmplifier() + 1)) : value;
    }

    // Golden Genesis zooms in as fast as it draws.
    @ModifyExpressionValue(method = "getFovMultiplier", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;getItemUseTime()I"))
    private int structuresexpanded$goldenGenesisZoom(int ticks) {
        return GoldenGenesis.drawn(((AbstractClientPlayerEntity) (Object) this).getActiveItem(), ticks);
    }
}
