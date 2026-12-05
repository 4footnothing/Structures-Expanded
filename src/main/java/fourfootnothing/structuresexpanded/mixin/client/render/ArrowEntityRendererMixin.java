package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.GoldenArrowState;
import fourfootnothing.structuresexpanded.item.GoldenArrow;
import net.minecraft.client.render.entity.ArrowEntityRenderer;
import net.minecraft.client.render.entity.SpectralArrowEntityRenderer;
import net.minecraft.client.render.entity.state.ArrowEntityRenderState;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Arrows from Golden Genesis are drawn golden: the spectral arrow's texture.
@Mixin(ArrowEntityRenderer.class)
public abstract class ArrowEntityRendererMixin {

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/projectile/ArrowEntity;Lnet/minecraft/client/render/entity/state/ArrowEntityRenderState;F)V", at = @At("TAIL"))
    private void structuresexpanded$golden(ArrowEntity arrow, ArrowEntityRenderState state, float tickProgress, CallbackInfo ci) {
        ((GoldenArrowState) state).structuresexpanded$setGolden(((GoldenArrow) arrow).structuresexpanded$isGolden());
    }

    @Inject(method = "getTexture(Lnet/minecraft/client/render/entity/state/ArrowEntityRenderState;)Lnet/minecraft/util/Identifier;", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$goldenTexture(ArrowEntityRenderState state, CallbackInfoReturnable<Identifier> cir) {
        if (((GoldenArrowState) state).structuresexpanded$isGolden()) {
            cir.setReturnValue(SpectralArrowEntityRenderer.TEXTURE);
        }
    }
}
