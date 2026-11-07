package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.StructureClearance;
import net.minecraft.world.gen.feature.SpringFeature;
import net.minecraft.world.gen.feature.SpringFeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpringFeature.class)
public class SpringFeatureMixin {

    // No springs in our structures: one on a chunk border sees the neighbour's not-yet-placed part as its opening, then gets sealed in (ice spire packed ice).
    @Inject(method = "generate", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$keepClear(FeatureContext<SpringFeatureConfig> context, CallbackInfoReturnable<Boolean> cir) {
        if (StructureClearance.blocksFeature(context.getWorld(), context.getOrigin(), 1, 1)) {
            cir.setReturnValue(false);
        }
    }
}
