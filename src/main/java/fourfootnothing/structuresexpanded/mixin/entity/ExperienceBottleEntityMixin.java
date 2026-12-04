package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.item.BottleOSafety;
import net.minecraft.entity.projectile.thrown.ExperienceBottleEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A thrown Bottle o' Safety (Used) splashes its stored experience back into its thrower instead of a bottle's few orbs (orbs if they're gone).
@Mixin(ExperienceBottleEntity.class)
public abstract class ExperienceBottleEntityMixin {

    @WrapOperation(method = "onCollision", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/ExperienceOrbEntity;spawn(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;I)V"))
    private void structuresexpanded$bottleOSafety(ServerWorld world, Vec3d pos, Vec3d velocity, int amount, Operation<Void> original) {
        ExperienceBottleEntity bottle = (ExperienceBottleEntity) (Object) this;
        int stored = BottleOSafety.stored(bottle.getStack());
        if (stored <= 0) {
            original.call(world, pos, velocity, amount);
        } else if (bottle.getOwner() instanceof ServerPlayerEntity player && player.isAlive()) {
            BottleOSafety.restore(player, stored);
        } else {
            original.call(world, pos, velocity, stored);
        }
    }
}
