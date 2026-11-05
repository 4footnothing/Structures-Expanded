package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.StructureClearance;
import net.minecraft.world.gen.feature.DiskFeature;
import net.minecraft.world.gen.feature.DiskFeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DiskFeature.class)
public class DiskFeatureMixin {

    // Disks (ice patches, sand, clay, gravel) don't eat into our structures (ice patches turned the ice spire's snow to packed ice).
    @Inject(method = "generate", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$keepClear(FeatureContext<DiskFeatureConfig> context, CallbackInfoReturnable<Boolean> cir) {
        if (StructureClearance.blocksFeature(context.getWorld(), context.getOrigin(), 4, 3)) {
            cir.setReturnValue(false);
        }
    }
}
