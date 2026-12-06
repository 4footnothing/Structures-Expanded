package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBoss;
import fourfootnothing.structuresexpanded.item.SlimeCrown;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.SlimeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The Slime King and his guard: their own base stats whenever setSize resets them (spawn, every load); neither splits into slimes when it dies.
// His baby slimes bite, though small slimes otherwise can't.
@Mixin(SlimeEntity.class)
public abstract class SlimeEntityMixin {

    @Inject(method = "setSize", at = @At("TAIL"))
    private void structuresexpanded$kingStats(int size, boolean heal, CallbackInfo ci) {
        SlimeKingBoss.baseStats((SlimeEntity) (Object) this);
    }

    @ModifyExpressionValue(method = "remove", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/mob/SlimeEntity;getSize()I", ordinal = 0))
    private int structuresexpanded$kingDoesNotSplit(int size) {
        return SlimeKingBoss.isGuardOrKing((SlimeEntity) (Object) this) ? 1 : size; // guard or king
    }

    // A slime's touch doesn't hurt a player in the Slime Crown, unless that player hit it.
    @Inject(method = "damage(Lnet/minecraft/entity/LivingEntity;)V", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$crownPeace(LivingEntity target, CallbackInfo ci) {
        if (SlimeCrown.spares((SlimeEntity) (Object) this, target)) {
            ci.cancel();
        }
    }

    @ModifyReturnValue(method = "canAttack", at = @At("RETURN"))
    private boolean structuresexpanded$babiesBite(boolean can) {
        return can || SlimeKingBoss.isBiter((SlimeEntity) (Object) this);
    }
}
