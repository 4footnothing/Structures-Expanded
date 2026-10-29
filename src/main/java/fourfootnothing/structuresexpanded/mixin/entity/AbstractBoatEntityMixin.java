package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(AbstractBoatEntity.class)
public abstract class AbstractBoatEntityMixin {

    // Rower: paddling forward pushes 1.5x as hard, so the boat's top speed is 1.5x (runs on the driver's client, which moves the boat).
    @ModifyConstant(method = "updatePaddles", constant = @Constant(floatValue = 0.04F))
    private float structuresexpanded$rower(float push) {
        return ((AbstractBoatEntity) (Object) this).getControllingPassenger() instanceof LivingEntity driver && driver.hasStatusEffect(ModEffects.ROWER)
                ? push * ModEffects.ROWER_SPEED : push;
    }
}
