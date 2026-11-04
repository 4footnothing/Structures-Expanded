package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaBowAccess;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaRodRing;
import fourfootnothing.structuresexpanded.underground.MiningMobs;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.BowAttackGoal;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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

    // Natural spawns in a mineshaft may become a mining mob, after vanilla's own gear.
    @Inject(method = "initialize", at = @At("TAIL"))
    private void structuresexpanded$miningSkeleton(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data, CallbackInfoReturnable<EntityData> cir) {
        MiningMobs.spawned((AbstractSkeletonEntity) (Object) this, world, reason);
    }
}
