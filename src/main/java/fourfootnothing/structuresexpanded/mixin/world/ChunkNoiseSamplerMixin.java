package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.sugar.Local;
import fourfootnothing.structuresexpanded.world.MountainDensity;
import net.minecraft.world.gen.chunk.AquiferSampler;
import net.minecraft.world.gen.chunk.ChunkNoiseSampler;
import net.minecraft.world.gen.noise.NoiseConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// Red desert basins lie under sea level: without this the open air in them would be filled with sea water.
@Mixin(ChunkNoiseSampler.class)
public abstract class ChunkNoiseSamplerMixin {

    @ModifyArg(method = "<init>", index = 6, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/gen/chunk/AquiferSampler;aquifer(Lnet/minecraft/world/gen/chunk/ChunkNoiseSampler;Lnet/minecraft/util/math/ChunkPos;Lnet/minecraft/world/gen/noise/NoiseRouter;Lnet/minecraft/util/math/random/RandomSplitter;IILnet/minecraft/world/gen/chunk/AquiferSampler$FluidLevelSampler;)Lnet/minecraft/world/gen/chunk/AquiferSampler;"))
    private AquiferSampler.FluidLevelSampler structuresexpanded$dryBasins(AquiferSampler.FluidLevelSampler levels, @Local(argsOnly = true) NoiseConfig config) {
        return config.getNoiseRouter().finalDensity() instanceof MountainDensity density ? density.dry(levels) : levels;
    }
}
