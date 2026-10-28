package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaBowAccess;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaRodRing;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.BowAttackGoal;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSkeletonEntity.class)
public abstract class AbstractSkeletonEntityMixin implements CoppercaBowAccess {

    @Shadow
    @Final
    private BowAttackGoal<AbstractSkeletonEntity> bowAttackGoal;

    // Lets Copperca shoot faster in phase 3/4.
    @Override
    public void structuresexpanded$setBowAttackInterval(int ticks) {
        this.bowAttackGoal.setAttackInterval(ticks);
    }

    // Phase 3: no shooting while his rod ring is empty or recharging.
    @Inject(method = "shootAt", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$coppercaRodAmmo(LivingEntity target, float pullProgress, CallbackInfo ci) {
        if (!CoppercaRodRing.canShoot((AbstractSkeletonEntity) (Object) this)) {
            ci.cancel();
        }
    }
}
