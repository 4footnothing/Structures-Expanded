package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.enchant.Slam;
import fourfootnothing.structuresexpanded.item.RocketElytra;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A player's swing (left click, also into the air): Slam. Gliding on Rocket Man's Elytra: no "moved too quickly" check.
@Mixin(ServerPlayNetworkHandler.class)
public abstract class ServerPlayNetworkHandlerMixin {

    @Shadow
    public ServerPlayerEntity player;

    @Inject(method = "onHandSwing", at = @At("TAIL"))
    private void structuresexpanded$slam(HandSwingC2SPacket packet, CallbackInfo ci) {
        Slam.swing(this.player, packet.getHand());
    }

    @Inject(method = "shouldCheckMovement", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$rocketElytra(boolean elytra, CallbackInfoReturnable<Boolean> cir) {
        if (elytra && RocketElytra.flying(this.player)) {
            cir.setReturnValue(false);
        }
    }
}
