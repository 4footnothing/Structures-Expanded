package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.world.MountainDensity;
import net.minecraft.world.gen.chunk.AquiferSampler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Vanilla's local water tables go by its quick guess of the ground, which over the stony flats' pulled-down hills still reads the hill:
// they'd fill the cut-away air with water walled in stone. Where the flats reshape the land no table stands over their top (MountainDensity.waterTop).
@Mixin(AquiferSampler.Impl.class)
public abstract class AquiferSamplerMixin {

    @WrapOperation(method = "getFluidLevel(III)Lnet/minecraft/world/gen/chunk/AquiferSampler$FluidLevel;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/chunk/AquiferSampler$Impl;getFluidBlockY(IIILnet/minecraft/world/gen/chunk/AquiferSampler$FluidLevel;IZ)I"))
    private int structuresexpanded$flatsWater(AquiferSampler.Impl aquifer, int blockX, int blockY, int blockZ, AquiferSampler.FluidLevel level, int surface,
                                              boolean nearSurface, Operation<Integer> original) {
        return Math.min(original.call(aquifer, blockX, blockY, blockZ, level, surface, nearSurface), MountainDensity.waterTop(blockX, blockZ));
    }
}
