package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.StructureClearance;
import net.minecraft.world.gen.feature.GeodeFeature;
import net.minecraft.world.gen.feature.GeodeFeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GeodeFeature.class)
public class GeodeFeatureMixin {

    // No geode cut into one of our structures.
    @Inject(method = "generate", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$keepClear(FeatureContext<GeodeFeatureConfig> context, CallbackInfoReturnable<Boolean> cir) {
        if (StructureClearance.blocksFeature(context.getWorld(), context.getOrigin(), 12, 12)) {
            cir.setReturnValue(false);
        }
    }
}
