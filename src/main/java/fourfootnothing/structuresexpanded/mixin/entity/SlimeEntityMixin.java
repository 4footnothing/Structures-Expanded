package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBoss;
import net.minecraft.entity.mob.SlimeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The Slime King: his own base stats whenever setSize resets them (spawn, every load); he doesn't split into slimes when he dies.
// His baby slimes bite, though small slimes otherwise can't.
@Mixin(SlimeEntity.class)
public abstract class SlimeEntityMixin {

    @Inject(method = "setSize", at = @At("TAIL"))
    private void structuresexpanded$kingStats(int size, boolean heal, CallbackInfo ci) {
        SlimeKingBoss.baseStats((SlimeEntity) (Object) this);
    }

    @ModifyExpressionValue(method = "remove", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/mob/SlimeEntity;getSize()I", ordinal = 0))
    private int structuresexpanded$kingDoesNotSplit(int size) {
        return SlimeKingBoss.isKing((SlimeEntity) (Object) this) ? 1 : size;
    }

    @ModifyReturnValue(method = "canAttack", at = @At("RETURN"))
    private boolean structuresexpanded$babiesBite(boolean can) {
        return can || SlimeKingBoss.isBiter((SlimeEntity) (Object) this);
    }
}
