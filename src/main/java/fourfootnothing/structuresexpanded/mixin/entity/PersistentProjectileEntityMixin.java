package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import fourfootnothing.structuresexpanded.enchant.Fireball;
import fourfootnothing.structuresexpanded.enchant.NoGravity;
import fourfootnothing.structuresexpanded.enchant.Resistance;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PersistentProjectileEntity.class)
public abstract class PersistentProjectileEntityMixin {

    // A boss's arrows (Copperca's Punch) knock back through Resistance.
    @ModifyExpressionValue(method = "knockback", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;getAttributeValue(Lnet/minecraft/registry/entry/RegistryEntry;)D"))
    private double structuresexpanded$bossPunch(double value, @Local(argsOnly = true) LivingEntity target) {
        return Resistance.isBoss(((PersistentProjectileEntity) (Object) this).getOwner()) ? Resistance.withoutResistance(target, value) : value;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void structuresexpanded$noGravity(CallbackInfo ci) {
        NoGravity.tick((PersistentProjectileEntity) (Object) this);
    }

    // Fireball arrows explode on whatever they hit (after the arrow's own hit).
    @Inject(method = "onEntityHit", at = @At("RETURN"))
    private void structuresexpanded$fireballEntity(EntityHitResult hit, CallbackInfo ci) {
        Fireball.explode((PersistentProjectileEntity) (Object) this);
    }

    @Inject(method = "onBlockHit", at = @At("RETURN"))
    private void structuresexpanded$fireballBlock(BlockHitResult hit, CallbackInfo ci) {
        Fireball.explode((PersistentProjectileEntity) (Object) this);
    }
}
