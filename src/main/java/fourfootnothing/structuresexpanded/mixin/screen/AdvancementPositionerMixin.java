package fourfootnothing.structuresexpanded.mixin.screen;

import fourfootnothing.structuresexpanded.advancement.AdvancementLayout;
import net.minecraft.advancement.AdvancementPositioner;
import net.minecraft.advancement.PlacedAdvancement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AdvancementPositioner.class)
public abstract class AdvancementPositionerMixin {

    // Our tab gets its own layout after vanilla's.
    @Inject(method = "arrangeForTree", at = @At("TAIL"))
    private static void structuresexpanded$layout(PlacedAdvancement root, CallbackInfo ci) {
        AdvancementLayout.arrange(root);
    }
}
