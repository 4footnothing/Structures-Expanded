package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.enchant.Rocketry;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(FireworkRocketEntity.class)
public abstract class FireworkRocketEntityMixin {

    @Shadow
    private LivingEntity shooter;

    // Rocketry elytra: the gliding boost's push (0.1) and target speed (1.5) are doubled, so the boost is twice as strong.
    @ModifyConstant(method = "tick", constant = {@Constant(doubleValue = 1.5), @Constant(doubleValue = 0.1)})
    private double structuresexpanded$rocketry(double value) {
        return value * Rocketry.boost(shooter);
    }
}
