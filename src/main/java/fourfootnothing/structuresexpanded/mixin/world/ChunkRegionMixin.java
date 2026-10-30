package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.StructureClearance;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkRegion.class)
public abstract class ChunkRegionMixin {

    // Most plants look for ground with the _WG height maps, which structures don't change, so they only ever see the terrain under a
    // structure. Over a Copper Temple they get the real surface instead, and grow on its grass.
    @Inject(method = "getTopY", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$templeSurface(Heightmap.Type heightmap, int x, int z, CallbackInfoReturnable<Integer> cir) {
        if (heightmap == Heightmap.Type.WORLD_SURFACE_WG || heightmap == Heightmap.Type.OCEAN_FLOOR_WG) {
            ChunkRegion region = (ChunkRegion) (Object) this;
            if (StructureClearance.growsOnTemple(region, x, z)) {
                cir.setReturnValue(region.getTopY(heightmap == Heightmap.Type.WORLD_SURFACE_WG ? Heightmap.Type.WORLD_SURFACE : Heightmap.Type.OCEAN_FLOOR, x, z));
            }
        }
    }
}
