package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(AbstractBoatEntity.class)
public abstract class AbstractBoatEntityMixin {

    // Rower: paddling forward pushes 1.5x as hard (Rower II: 5x), so the boat's top speed is that much higher (runs on the driver's client,
    // which moves the boat).
    @ModifyConstant(method = "updatePaddles", constant = @Constant(floatValue = 0.04F))
    private float structuresexpanded$rower(float push) {
        StatusEffectInstance rower = ((AbstractBoatEntity) (Object) this).getControllingPassenger() instanceof LivingEntity driver ? driver.getStatusEffect(ModEffects.ROWER) : null;
        return rower == null ? push : push * (rower.getAmplifier() > 0 ? ModEffects.ROWER_SPEED_2 : ModEffects.ROWER_SPEED);
    }
}
