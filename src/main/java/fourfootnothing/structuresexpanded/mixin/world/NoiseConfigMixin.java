package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import fourfootnothing.structuresexpanded.world.MountainDensity;
import net.minecraft.block.Blocks;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.noise.NoiseRouter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Montane jungle and alpine taiga mountains: stone worlds (the overworld's kinds) get their terrain density wrapped in MountainDensity.
@Mixin(NoiseConfig.class)
public abstract class NoiseConfigMixin {

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/gen/noise/NoiseRouter;apply(Lnet/minecraft/world/gen/densityfunction/DensityFunction$DensityFunctionVisitor;)Lnet/minecraft/world/gen/noise/NoiseRouter;"))
    private NoiseRouter structuresexpanded$mountains(NoiseRouter router, @Local(argsOnly = true) ChunkGeneratorSettings settings, @Local(argsOnly = true) long seed) {
        if (!settings.defaultBlock().isOf(Blocks.STONE)) {
            return router;
        }
        return new NoiseRouter(router.barrierNoise(), router.fluidLevelFloodednessNoise(), router.fluidLevelSpreadNoise(), router.lavaNoise(),
                router.temperature(), router.vegetation(), router.continents(), router.erosion(), router.depth(), router.ridges(),
                router.initialDensityWithoutJaggedness(),
                new MountainDensity(router.finalDensity(), seed, router.temperature(), router.vegetation(), router.continents()),
                router.veinToggle(), router.veinRidged(), router.veinGap());
    }
}
