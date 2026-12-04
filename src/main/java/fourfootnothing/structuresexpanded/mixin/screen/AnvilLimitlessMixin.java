package fourfootnothing.structuresexpanded.mixin.screen;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.advancement.AnvilAdvancements;
import fourfootnothing.structuresexpanded.enchant.Limitless;
import fourfootnothing.structuresexpanded.enchant.Reset;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.screen.AnvilScreenHandler;
import net.minecraft.screen.Property;
import net.minecraft.screen.ScreenHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Limitless: no Too Expensive cap for a job on an item that has it or gets it (Limitless). Putting it on costs 40 flat; costs stop at 32,767
// (the screen gets them as a short). Survival players who hit the cap get Denied.
@Mixin(AnvilScreenHandler.class)
public class AnvilLimitlessMixin {

    @Shadow
    @Final
    private Property levelCost;

    // vanilla: if (levelCost >= 40 && !player.isInCreativeMode()) no result
    @WrapOperation(method = "updateResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerEntity;isInCreativeMode()Z", ordinal = 1))
    private boolean structuresexpanded$limitless(PlayerEntity player, Operation<Boolean> original) {
        Inventory input = ((ForgingScreenHandlerAccessor) this).structuresexpanded$getInput();
        if (original.call(player) || Limitless.uncapped(input.getStack(0), input.getStack(1)) || Reset.job(input.getStack(0), input.getStack(1)) != null) {
            return true;
        }
        AnvilAdvancements.denied(player);
        return false;
    }

    @Inject(method = "updateResult", at = @At("TAIL"))
    private void structuresexpanded$limitlessCost(CallbackInfo ci) {
        Inventory input = ((ForgingScreenHandlerAccessor) this).structuresexpanded$getInput();
        if (!((ScreenHandler) (Object) this).getSlot(2).hasStack() || !Limitless.uncapped(input.getStack(0), input.getStack(1))) {
            return;
        }
        levelCost.set(Limitless.applying(input.getStack(0), input.getStack(1)) ? Limitless.APPLY_COST : Math.min(levelCost.get(), Short.MAX_VALUE));
    }
}
