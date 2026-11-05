package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.boss.pupil.PupilFangSnowballs;
import net.minecraft.entity.mob.EvokerFangsEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EvokerFangsEntity.class)
public abstract class EvokerFangsEntityMixin {

    // The moment a fang comes up (server: it tells clients to play the bite once): the Pupil's and The Illusioner's also shoot a snowball.
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;sendEntityStatus(Lnet/minecraft/entity/Entity;B)V"))
    private void structuresexpanded$pupilSnowball(CallbackInfo ci) {
        PupilFangSnowballs.onRise((EvokerFangsEntity) (Object) this);
    }
}
