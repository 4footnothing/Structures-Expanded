package fourfootnothing.structuresexpanded.mixin.block;

import fourfootnothing.structuresexpanded.enchant.Featherweight;
import net.minecraft.block.PowderSnowBlock;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PowderSnowBlock.class)
public abstract class PowderSnowBlockMixin {

    // Featherweight boots walk on powder snow like leather boots.
    @Inject(method = "canWalkOnPowderSnow", at = @At("HEAD"), cancellable = true)
    private static void structuresexpanded$featherweight(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (Featherweight.isWorn(entity)) {
            cir.setReturnValue(true);
        }
    }
}
