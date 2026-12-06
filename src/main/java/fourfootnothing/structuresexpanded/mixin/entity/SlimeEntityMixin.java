package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBoss;
import fourfootnothing.structuresexpanded.item.SlimeCrown;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.util.math.Vec3d;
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

    // A crowned slime's rider sits on its crown's band, not hidden inside it (SlimeCrown).
    @ModifyReturnValue(method = "getPassengerAttachmentPos", at = @At("RETURN"))
    private Vec3d structuresexpanded$crownRider(Vec3d pos, Entity passenger, EntityDimensions dimensions, float scale) {
        double lift = SlimeCrown.riderLift((SlimeEntity) (Object) this, dimensions.height());
        return lift == 0 ? pos : pos.add(0, lift, 0);
    }

    @ModifyReturnValue(method = "canAttack", at = @At("RETURN"))
    private boolean structuresexpanded$babiesBite(boolean can) {
        return can || SlimeKingBoss.isBiter((SlimeEntity) (Object) this);
    }
}
