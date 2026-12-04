package fourfootnothing.structuresexpanded.mixin.client.render;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.AbstractZombieModel;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.ZombieEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractZombieModel.class)
public abstract class AbstractZombieModelMixin {

    // Zombies hold both arms out after the biped pose is set: a shield arm (BipedEntityRendererMixin) goes back to blocking.
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/ZombieEntityRenderState;)V", at = @At("TAIL"))
    private void structuresexpanded$shieldArm(ZombieEntityRenderState state, CallbackInfo ci) {
        BipedEntityModel<?> model = (BipedEntityModel<?>) (Object) this;
        if (state.leftArmPose == BipedEntityModel.ArmPose.BLOCK) {
            block(model.leftArm, 1);
        }
        if (state.rightArmPose == BipedEntityModel.ArmPose.BLOCK) {
            block(model.rightArm, -1);
        }
    }

    private static void block(ModelPart arm, float side) { // BipedEntityModel.positionBlockingArm, from a still arm
        arm.pitch = -0.9424779F;
        arm.yaw = side * 0.5235988F;
        arm.roll = 0;
    }
}
