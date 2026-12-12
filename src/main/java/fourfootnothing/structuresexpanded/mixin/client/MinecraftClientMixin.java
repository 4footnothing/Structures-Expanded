package fourfootnothing.structuresexpanded.mixin.client;

import fourfootnothing.structuresexpanded.client.render.CoppercaOrbClient;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {

    // Every attack press, even one released before the next tick and during the attack cooldown: Copperca's orbs (marker stands, no hitbox).
    @Inject(method = "doAttack", at = @At("HEAD"))
    private void structuresexpanded$orbHit(CallbackInfoReturnable<Boolean> cir) {
        CoppercaOrbClient.attack((MinecraftClient) (Object) this);
    }
}
