package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.CopperCureRenderState;
import fourfootnothing.structuresexpanded.client.render.CopperGlint;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Copies the player's armour glint (Copper Cure / Negotiator) into their render state each frame.
@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {

    @Inject(method = "updateRenderState(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V", at = @At("TAIL"))
    private void structuresexpanded$copperCure(AbstractClientPlayerEntity player, PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
        ((CopperCureRenderState) state).structuresexpanded$setGlint(CopperGlint.forPlayer(player));
    }
}
