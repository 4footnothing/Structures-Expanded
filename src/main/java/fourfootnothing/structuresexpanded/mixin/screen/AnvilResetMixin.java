package fourfootnothing.structuresexpanded.mixin.screen;

import fourfootnothing.structuresexpanded.enchant.Reset;
import net.minecraft.inventory.Inventory;
import net.minecraft.screen.AnvilScreenHandler;
import net.minecraft.screen.Property;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A Reset book's job (Reset.job) replaces whatever vanilla made of the two (it can't apply the book), after every way out of updateResult;
// the book is used up.
@Mixin(AnvilScreenHandler.class)
public class AnvilResetMixin {

    @Shadow
    @Final
    private Property levelCost;
    @Shadow
    private boolean keepSecondSlot;
    @Shadow
    private int repairItemUsage;

    @Inject(method = "updateResult", at = @At("RETURN"))
    private void structuresexpanded$reset(CallbackInfo ci) {
        ForgingScreenHandlerAccessor forging = (ForgingScreenHandlerAccessor) this;
        Inventory input = forging.structuresexpanded$getInput();
        Reset.Job job = Reset.job(input.getStack(0), input.getStack(1));
        if (job != null) {
            forging.structuresexpanded$getOutput().setStack(0, job.result());
            levelCost.set(job.cost());
            keepSecondSlot = false;
            repairItemUsage = 0;
        }
    }
}
