package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.boss.lancaster.LancasterBoss;
import net.minecraft.entity.ai.goal.HoldInHandsGoal;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HoldInHandsGoal.class)
public abstract class HoldInHandsGoalMixin<T extends MobEntity> {

    @Shadow
    @Final
    private T actor;

    // Lancaster never drinks the wandering trader's invisibility potion (or milk): effects don't take on him, so he kept drinking.
    @Inject(method = "canStart", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$lancasterStaysVisible(CallbackInfoReturnable<Boolean> cir) {
        if (LancasterBoss.isLancaster(actor)) {
            cir.setReturnValue(false);
        }
    }
}
