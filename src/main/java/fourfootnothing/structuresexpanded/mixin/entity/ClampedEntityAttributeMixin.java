package fourfootnothing.structuresexpanded.mixin.entity;

import net.minecraft.entity.attribute.ClampedEntityAttribute;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClampedEntityAttribute.class)
public class ClampedEntityAttributeMixin {

    @Shadow
    @Final
    @Mutable
    private double maxValue;

    // Vanilla caps max health at 1024, so 1000 HP bosses (Golem, The Illusioner) lost their per-player boost (BossScaling, up to x2).
    @Inject(method = "<init>", at = @At("RETURN"))
    private void structuresexpanded$raiseHealthCap(String translationKey, double fallback, double min, double max, CallbackInfo ci) {
        if (translationKey.equals("attribute.name.max_health")) {
            this.maxValue = Math.max(max, 2048);
        }
    }
}
