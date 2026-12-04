package fourfootnothing.structuresexpanded.mixin.client.render;

import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BipedEntityRenderer.class)
public abstract class BipedEntityRendererMixin {

    // A mob holding up a shield (MobShields) gets the player's blocking arm (vanilla gives mobs only empty / item poses).
    @Inject(method = "getArmPose(Lnet/minecraft/entity/mob/MobEntity;Lnet/minecraft/util/Arm;)Lnet/minecraft/client/render/entity/model/BipedEntityModel$ArmPose;",
            at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$shieldArm(MobEntity mob, Arm arm, CallbackInfoReturnable<BipedEntityModel.ArmPose> cir) {
        if (mob.isUsingItem() && mob.getActiveItem().contains(DataComponentTypes.BLOCKS_ATTACKS)
                && (mob.getActiveHand() == Hand.MAIN_HAND ? mob.getMainArm() : mob.getMainArm().getOpposite()) == arm) {
            cir.setReturnValue(BipedEntityModel.ArmPose.BLOCK);
        }
    }
}
