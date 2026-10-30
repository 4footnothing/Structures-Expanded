package fourfootnothing.structuresexpanded.mixin.screen;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.advancement.RevealedBranch;
import net.minecraft.advancement.AdvancementDisplays;
import net.minecraft.advancement.PlacedAdvancement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

@Mixin(AdvancementDisplays.class)
public abstract class AdvancementDisplaysMixin {

    // Counted as done only for working out what's visible.
    @WrapOperation(method = "shouldDisplay(Lnet/minecraft/advancement/PlacedAdvancement;Lit/unimi/dsi/fastutil/Stack;Ljava/util/function/Predicate;Lnet/minecraft/advancement/AdvancementDisplays$ResultConsumer;)Z",
            at = @At(value = "INVOKE", target = "Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z"))
    private static boolean structuresexpanded$revealBranch(Predicate<PlacedAdvancement> done, Object advancement, Operation<Boolean> original) {
        return original.call(done, advancement) || RevealedBranch.shows((PlacedAdvancement) advancement, done);
    }
}
