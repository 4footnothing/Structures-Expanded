package fourfootnothing.structuresexpanded.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.item.SmithingUpgrade;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

    @Shadow
    private ItemStack currentStack;

    // Smithing upgrade stars over the held item's name (fading with it).
    @WrapOperation(method = "renderHeldItemTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithBackground(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;IIII)V"))
    private void structuresexpanded$stars(DrawContext context, TextRenderer textRenderer, Text name, int x, int y, int width, int color, Operation<Void> original) {
        original.call(context, textRenderer, name, x, y, width, color);
        Text stars = SmithingUpgrade.stars(currentStack);
        if (stars != null) {
            int starsWidth = textRenderer.getWidth(stars);
            original.call(context, textRenderer, stars, x + (width - starsWidth) / 2, y - 10, starsWidth, color);
        }
    }

    // Effects that last forever (Insomniac, Rower, Everlasting Swiftness, helmets, Support...) only show in the inventory, not the
    // top-right corner. Harmful ones (Degradation in the temple) still show.
    @WrapOperation(method = "renderStatusEffectOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/effect/StatusEffectInstance;shouldShowIcon()Z"))
    private boolean structuresexpanded$hideForever(StatusEffectInstance effect, Operation<Boolean> original) {
        return original.call(effect) && !(effect.isInfinite() && effect.getEffectType().value().getCategory() != StatusEffectCategory.HARMFUL);
    }
}
