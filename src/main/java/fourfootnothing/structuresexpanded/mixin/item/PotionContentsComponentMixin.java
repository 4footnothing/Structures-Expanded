package fourfootnothing.structuresexpanded.mixin.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.potion.ModPotions;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.potion.Potions;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@Mixin(PotionContentsComponent.class)
public abstract class PotionContentsComponentMixin {

    // A bottle's colour only mixes effects that show particles, and Everlasting Swiftness hides its own: without this it looks like water.
    @Inject(method = "getColor(I)I", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$everlastingSwiftnessColour(int defaultColor, CallbackInfoReturnable<Integer> cir) {
        PotionContentsComponent contents = (PotionContentsComponent) (Object) this;
        if (contents.customColor().isEmpty() && contents.matches(ModPotions.EVERLASTING_SPEED)) {
            cir.setReturnValue(new PotionContentsComponent(Potions.SWIFTNESS).getColor());
        }
    }

    // Our effects have no attribute modifiers, so vanilla shows no "When Applied:" part: add one line per effect saying what it does
    // (lang effect.structuresexpanded.<id>.when_applied; blue = good, red = bad, like vanilla's modifiers).
    @Inject(method = "buildTooltip(Ljava/lang/Iterable;Ljava/util/function/Consumer;FF)V", at = @At("TAIL"))
    private static void structuresexpanded$whenApplied(Iterable<StatusEffectInstance> effects, Consumer<Text> tooltip, float durationMultiplier, float tickRate, CallbackInfo ci) {
        List<Text> lines = new ArrayList<>();
        boolean vanillaHeader = false;
        for (StatusEffectInstance effect : effects) {
            RegistryEntry<StatusEffect> type = effect.getEffectType();
            boolean[] modifiers = {false};
            type.value().forEachAttributeModifier(effect.getAmplifier(), (attribute, modifier) -> modifiers[0] = true);
            vanillaHeader |= modifiers[0];
            type.getKey().filter(key -> key.getValue().getNamespace().equals(Structuresexpanded.MOD_ID)).ifPresent(key -> lines.add(
                    Text.translatable("effect.structuresexpanded." + key.getValue().getPath() + ".when_applied")
                            .formatted(type.value().getCategory() == StatusEffectCategory.HARMFUL ? Formatting.RED : Formatting.BLUE)));
        }
        if (lines.isEmpty()) {
            return;
        }
        if (!vanillaHeader) {
            tooltip.accept(ScreenTexts.EMPTY);
            tooltip.accept(Text.translatable("potion.whenDrank").formatted(Formatting.DARK_PURPLE));
        }
        lines.forEach(tooltip);
    }
}
