package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.advancement.FishingAdvancements;
import net.minecraft.entity.ai.goal.TemptGoal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A mob starting to follow a player's held item: a pig after a carrot on a stick is Caught A Pig!.
@Mixin(TemptGoal.class)
public abstract class TemptGoalMixin {

    @Shadow
    @Final
    protected MobEntity mob;
    @Shadow
    protected PlayerEntity closestPlayer;

    @Inject(method = "start", at = @At("TAIL"))
    private void structuresexpanded$tempted(CallbackInfo ci) {
        if (this.closestPlayer instanceof ServerPlayerEntity player) {
            FishingAdvancements.tempted(this.mob, player);
        }
    }
}
