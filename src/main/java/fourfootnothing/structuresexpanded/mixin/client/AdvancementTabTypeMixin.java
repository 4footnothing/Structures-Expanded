package fourfootnothing.structuresexpanded.mixin.client;

import fourfootnothing.structuresexpanded.client.screen.AdvancementView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

// Tabs on the right / below the window follow its bigger size (AdvancementView).
@Mixin(targets = "net.minecraft.client.gui.screen.advancement.AdvancementTabType")
public abstract class AdvancementTabTypeMixin {

    @ModifyConstant(method = "getTabX", constant = @Constant(intValue = 248))
    private int structuresexpanded$rightEdge(int x) {
        return AdvancementView.width() - 4;
    }

    @ModifyConstant(method = "getTabY", constant = @Constant(intValue = 136))
    private int structuresexpanded$bottomEdge(int y) {
        return AdvancementView.height() - 4;
    }
}
