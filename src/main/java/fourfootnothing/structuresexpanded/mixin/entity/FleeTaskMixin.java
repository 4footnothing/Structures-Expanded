package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.backport.CamelHuskEntity;
import net.minecraft.entity.ai.brain.task.FleeTask;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A camel husk a mob rides doesn't panic (vanilla 1.21.11).
@Mixin(FleeTask.class)
public abstract class FleeTaskMixin {

    @Inject(method = "shouldRun(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/mob/PathAwareEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$riddenCamelHusk(ServerWorld world, PathAwareEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof CamelHuskEntity camel && camel.isMobControlled()) {
            cir.setReturnValue(false);
        }
    }
}
