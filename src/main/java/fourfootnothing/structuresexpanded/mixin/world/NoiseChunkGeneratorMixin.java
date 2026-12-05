package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.CreekFeature;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NoiseChunkGenerator.class)
public class NoiseChunkGeneratorMixin {

    // Creeks are cut once the surface is laid, before any neighbour grows trees or plants into the chunk (they'd float over the cut).
    @Inject(method = "buildSurface(Lnet/minecraft/world/ChunkRegion;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/noise/NoiseConfig;Lnet/minecraft/world/chunk/Chunk;)V", at = @At("TAIL"))
    private void structuresexpanded$cutCreeks(ChunkRegion region, StructureAccessor structures, NoiseConfig noise, Chunk chunk, CallbackInfo ci) {
        if (region.toServerWorld().getRegistryKey() == World.OVERWORLD) {
            CreekFeature.cut(region, chunk, noise);
        }
    }
}
