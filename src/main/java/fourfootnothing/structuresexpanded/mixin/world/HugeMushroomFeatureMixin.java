package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.StructureClearance;
import net.minecraft.world.gen.feature.HugeMushroomFeature;
import net.minecraft.world.gen.feature.HugeMushroomFeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HugeMushroomFeature.class)
public class HugeMushroomFeatureMixin {

    // Dark forest huge mushrooms don't grow into our structures (only worldgen: bone meal still works).
    @Inject(method = "generate", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$keepClear(FeatureContext<HugeMushroomFeatureConfig> context, CallbackInfoReturnable<Boolean> cir) {
        if (StructureClearance.blocksFeature(context.getWorld(), context.getOrigin(), 4, 14)) {
            cir.setReturnValue(false);
        }
    }
}
