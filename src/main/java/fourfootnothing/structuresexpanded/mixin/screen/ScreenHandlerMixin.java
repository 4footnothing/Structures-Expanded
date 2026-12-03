package fourfootnothing.structuresexpanded.mixin.screen;

import fourfootnothing.structuresexpanded.item.ThrownAxe;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.collection.DefaultedList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A thrown axe's stand-in stays where it is: no click, shift click, drop (Q) or number-key / offhand swap moves it (client and server alike).
@Mixin(ScreenHandler.class)
public abstract class ScreenHandlerMixin {

    @Shadow
    @Final
    public DefaultedList<Slot> slots;

    @Inject(method = "onSlotClick", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$keepThrownAxe(int slotIndex, int button, SlotActionType actionType, PlayerEntity player, CallbackInfo ci) {
        boolean slot = slotIndex >= 0 && slotIndex < slots.size() && ThrownAxe.isOne(slots.get(slotIndex).getStack());
        boolean swap = actionType == SlotActionType.SWAP && (button >= 0 && button < 9 || button == 40)
                && ThrownAxe.isOne(player.getInventory().getStack(button));
        if (slot || swap || ThrownAxe.isOne(((ScreenHandler) (Object) this).getCursorStack())) {
            ci.cancel();
        }
    }
}
