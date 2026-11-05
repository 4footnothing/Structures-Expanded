package fourfootnothing.structuresexpanded.mixin.item;

import fourfootnothing.structuresexpanded.enchant.Takeoff;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.FireworkRocketItem;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FireworkRocketItem.class)
public class FireworkRocketItemMixin {

    // Takeoff: a rocket used standing still launches the wearer instead of doing nothing.
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$takeoff(World world, PlayerEntity user, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (Takeoff.canTakeOff(user)) {
            Takeoff.launch(world, user, user.getStackInHand(hand));
            cir.setReturnValue(ActionResult.SUCCESS);
        }
    }

    // Looking at a block would fire the rocket into it: pass so use() takes off instead.
    @Inject(method = "useOnBlock", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$takeoffOnBlock(ItemUsageContext context, CallbackInfoReturnable<ActionResult> cir) {
        if (context.getPlayer() != null && Takeoff.canTakeOff(context.getPlayer())) {
            cir.setReturnValue(ActionResult.PASS);
        }
    }
}
