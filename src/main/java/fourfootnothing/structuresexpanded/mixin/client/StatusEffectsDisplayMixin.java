package fourfootnothing.structuresexpanded.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.StatusEffectsDisplay;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The inventory's wide effect boxes grow to fit long names (Alexnoseder's Revenge) as far as the screen allows; their sprite is
// nine-sliced so it stretches cleanly (assets/minecraft/.../effect_background_large.png.mcmeta).
@Mixin(StatusEffectsDisplay.class)
public abstract class StatusEffectsDisplayMixin {

    @Unique
    private static final int TEXT_X = 28, PADDING = 6; // where vanilla starts the name, and room after it

    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow
    @Final
    private HandledScreen<?> parent;

    @Unique
    private int structuresexpanded$width = 120;

    @Shadow
    protected abstract Text getStatusEffectDescription(StatusEffectInstance effect);

    @Inject(method = "drawStatusEffectBackgrounds", at = @At("HEAD"))
    private void structuresexpanded$measure(DrawContext context, int x, int height, Iterable<StatusEffectInstance> effects, boolean wide, CallbackInfo ci) {
        int width = 120;
        for (StatusEffectInstance effect : effects) {
            width = Math.max(width, client.textRenderer.getWidth(getStatusEffectDescription(effect)) + TEXT_X + PADDING);
        }
        structuresexpanded$width = Math.max(120, Math.min(width, parent.width - x));
    }

    @ModifyConstant(method = "drawStatusEffectBackgrounds", constant = @Constant(intValue = 120))
    private int structuresexpanded$wideBox(int width) {
        return structuresexpanded$width;
    }
}
