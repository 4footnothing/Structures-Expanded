package fourfootnothing.structuresexpanded.mixin.screen;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.advancement.AdvancementLayout;
import net.minecraft.advancement.AdvancementDisplays;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.advancement.PlacedAdvancement;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

@Mixin(AdvancementDisplays.class)
public abstract class AdvancementDisplaysMixin {

    private static final Identifier SECRET = Structuresexpanded.id("other/bucket_of_fish");

    // Our whole tab shows from the start, not done ones greyed out (counted as done only for working out what's visible); I Did This Once stays a secret.
    @WrapOperation(method = "shouldDisplay(Lnet/minecraft/advancement/PlacedAdvancement;Lit/unimi/dsi/fastutil/Stack;Ljava/util/function/Predicate;Lnet/minecraft/advancement/AdvancementDisplays$ResultConsumer;)Z",
            at = @At(value = "INVOKE", target = "Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z"))
    private static boolean structuresexpanded$revealBranch(Predicate<PlacedAdvancement> done, Object advancement, Operation<Boolean> original) {
        PlacedAdvancement placed = (PlacedAdvancement) advancement;
        return original.call(done, advancement) || placed.getRoot().getAdvancementEntry().id().equals(AdvancementLayout.ROOT) && !placed.getAdvancementEntry().id().equals(SECRET);
    }
}
