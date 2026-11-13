package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.boss.pupil.PupilFangSnowballs;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.EvokerFangsEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EvokerFangsEntity.class)
public abstract class EvokerFangsEntityMixin {

    @Shadow
    private int warmup;

    // The Pupil's fangs wait longer before they bite, their spots marked meanwhile (PupilFangSnowballs.warn).
    @Inject(method = "<init>(Lnet/minecraft/world/World;DDDFILnet/minecraft/entity/LivingEntity;)V", at = @At("TAIL"))
    private void structuresexpanded$pupilWarning(World world, double x, double y, double z, float yaw, int warmup, LivingEntity owner, CallbackInfo ci) {
        this.warmup += PupilFangSnowballs.extraWarmup(owner);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void structuresexpanded$pupilMark(CallbackInfo ci) {
        if (warmup > 0) {
            PupilFangSnowballs.warn((EvokerFangsEntity) (Object) this);
        }
    }

    // The moment a fang comes up (server: it tells clients to play the bite once): the Pupil's and The Illusioner's also shoot a snowball.
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;sendEntityStatus(Lnet/minecraft/entity/Entity;B)V"))
    private void structuresexpanded$pupilSnowball(CallbackInfo ci) {
        PupilFangSnowballs.onRise((EvokerFangsEntity) (Object) this);
    }
}
