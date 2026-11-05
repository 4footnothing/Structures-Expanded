package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.StructureClearance;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.IceSpikeFeature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(IceSpikeFeature.class)
public class IceSpikeFeatureMixin {

    // Ice spikes don't grow into our structures (the ice spire stood full of them).
    @Inject(method = "generate", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$keepClear(FeatureContext<DefaultFeatureConfig> context, CallbackInfoReturnable<Boolean> cir) {
        if (StructureClearance.blocksFeature(context.getWorld(), context.getOrigin(), 8, 60)) {
            cir.setReturnValue(false);
        }
    }
}
