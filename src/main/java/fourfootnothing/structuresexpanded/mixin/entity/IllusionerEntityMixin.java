package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.IllusionerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IllusionerEntity.class)
public abstract class IllusionerEntityMixin {

    // The Illusioner of the ice spire shoots icicles, not arrows.
    @Inject(method = "shootAt", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$icicles(LivingEntity target, float pullProgress, CallbackInfo ci) {
        if (IllusionerBoss.shoot((IllusionerEntity) (Object) this, target)) {
            ci.cancel();
        }
    }
}
