package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.CopperCureRenderState;
import fourfootnothing.structuresexpanded.client.render.CopperGlint;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// While a Copper Cure / Negotiator player's armour is drawn, EquipmentRendererMixin swaps in their coloured glint.
@Mixin(ArmorFeatureRenderer.class)
public class ArmorFeatureRendererMixin {

    private static final String RENDER = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V";

    @Inject(method = RENDER, at = @At("HEAD"))
    private void structuresexpanded$startCopperGlint(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, BipedEntityRenderState state, float limbAngle, float limbDistance, CallbackInfo ci) {
        CopperGlint.armour = state instanceof CopperCureRenderState glint ? glint.structuresexpanded$getGlint() : null;
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void structuresexpanded$endCopperGlint(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, BipedEntityRenderState state, float limbAngle, float limbDistance, CallbackInfo ci) {
        CopperGlint.armour = null;
    }
}
