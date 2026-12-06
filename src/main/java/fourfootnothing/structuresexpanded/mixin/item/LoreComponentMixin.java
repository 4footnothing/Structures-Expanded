package fourfootnothing.structuresexpanded.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.item.Perks;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.Consumer;

// Perk lines show gold (Perks).
@Mixin(LoreComponent.class)
public abstract class LoreComponentMixin {

    @WrapOperation(method = "appendTooltip", at = @At(value = "INVOKE", target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V"))
    private void structuresexpanded$perks(List<Text> lines, Consumer<Text> consumer, Operation<Void> original) {
        original.call(lines, (Consumer<Text>) line -> consumer.accept(Perks.style(line)));
    }
}
