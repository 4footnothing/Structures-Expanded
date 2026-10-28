package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.server.network.ServerPlayerEntity;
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
}
