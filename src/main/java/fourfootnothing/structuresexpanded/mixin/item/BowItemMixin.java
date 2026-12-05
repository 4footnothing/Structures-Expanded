package fourfootnothing.structuresexpanded.mixin.item;

import com.llamalad7.mixinextras.sugar.Local;
import fourfootnothing.structuresexpanded.item.GoldenGenesis;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// Golden Genesis draws 1.5x as fast.
@Mixin(BowItem.class)
public abstract class BowItemMixin {

    @ModifyArg(method = "onStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/BowItem;getPullProgress(I)F"))
    private int structuresexpanded$goldenGenesis(int ticks, @Local(argsOnly = true) ItemStack stack) {
        return GoldenGenesis.drawn(stack, ticks);
    }
}
