package fourfootnothing.structuresexpanded.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.enchant.Limitless;
import net.minecraft.client.gui.screen.ingame.AnvilScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.screen.AnvilScreenHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// No "Too Expensive!" over a Limitless job: its cost shows instead (AnvilLimitlessMixin lets the result through).
@Mixin(AnvilScreen.class)
public class AnvilScreenMixin {

    @WrapOperation(method = "drawForeground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;isInCreativeMode()Z"))
    private boolean structuresexpanded$limitless(ClientPlayerEntity player, Operation<Boolean> original) {
        AnvilScreenHandler handler = ((AnvilScreen) (Object) this).getScreenHandler();
        return original.call(player) || Limitless.uncapped(handler.getSlot(0).getStack(), handler.getSlot(1).getStack());
    }
}
