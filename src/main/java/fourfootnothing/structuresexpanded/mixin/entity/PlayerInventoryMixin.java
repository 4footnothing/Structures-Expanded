package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.item.ThrownAxe;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A thrown axe's stand-in can't be dropped from the hotbar (Q), on the client or the server.
@Mixin(PlayerInventory.class)
public abstract class PlayerInventoryMixin {

    @Shadow
    public abstract ItemStack getSelectedStack();

    @Inject(method = "dropSelectedItem", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$keepThrownAxe(boolean entireStack, CallbackInfoReturnable<ItemStack> cir) {
        if (ThrownAxe.isOne(getSelectedStack())) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }
}
