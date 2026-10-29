package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.item.EndermanPearl;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderPearlEntity.class)
public abstract class EnderPearlEntityMixin {

    // Where the pearl lands is where its thrower goes: that distance counts towards Teleporter (same dimension only).
    @Inject(method = "onCollision", at = @At("HEAD"))
    private void structuresexpanded$teleportDistance(HitResult hit, CallbackInfo ci) {
        EnderPearlEntity pearl = (EnderPearlEntity) (Object) this;
        if (!pearl.getWorld().isClient() && pearl.getOwner() instanceof ServerPlayerEntity player && player.isAlive() && player.getWorld() == pearl.getWorld()) {
            ProgressAdvancements.pearl(player, player.getPos().distanceTo(pearl.getPos()));
        }
    }

    // An Enderman Pearl never brings an endermite...
    @WrapOperation(method = "onCollision", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;spawnEntity(Lnet/minecraft/entity/Entity;)Z"))
    private boolean structuresexpanded$noEndermite(ServerWorld world, Entity endermite, Operation<Boolean> original) {
        return !EndermanPearl.isOne((EnderPearlEntity) (Object) this) && original.call(world, endermite);
    }

    // ...and doesn't hurt its thrower.
    @WrapOperation(method = "onCollision", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;damage(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/damage/DamageSource;F)Z"))
    private boolean structuresexpanded$noDamage(ServerPlayerEntity player, ServerWorld world, DamageSource source, float amount, Operation<Boolean> original) {
        return !EndermanPearl.isOne((EnderPearlEntity) (Object) this) && original.call(player, world, source, amount);
    }
}
