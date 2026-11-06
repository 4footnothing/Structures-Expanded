package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.item.RocketElytra;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Rocket Man's Elytra: the glide's move this tick is stretched (RocketElytra.stretch); its velocity stays as vanilla worked it out.
@Mixin(LivingEntity.class)
public abstract class LivingEntityGlidingMixin {

    @WrapOperation(method = "travelGliding", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;move(Lnet/minecraft/entity/MovementType;Lnet/minecraft/util/math/Vec3d;)V"))
    private void structuresexpanded$rocketElytra(LivingEntity entity, MovementType type, Vec3d movement, Operation<Void> original) {
        original.call(entity, type, movement.multiply(RocketElytra.stretch(entity, movement.length())));
    }
}
