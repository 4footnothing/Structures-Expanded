package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.world.StructureClearance;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(ChunkRegion.class)
public abstract class ChunkRegionMixin {

    // Copper Temple pieces per chunk of this region, looked up once (a region is one chunk's generation step, on one thread).
    @Unique
    private final Long2ObjectMap<List<BlockBox>> structuresexpanded$temples = new Long2ObjectOpenHashMap<>();
    @Unique
    private long structuresexpanded$lastChunk = Long.MIN_VALUE; // nearly every call is for the same chunk as the one before (ores ask thousands of times)
    @Unique
    private List<BlockBox> structuresexpanded$lastTemples;

    // Most plants look for ground with the _WG height maps, which structures don't change, so they only ever see the terrain under a
    // structure. Over a Copper Temple they get the real surface instead, and grow on its grass.
    // A return-value hook allocates nothing per call (a cancellable inject would, on every height lookup of worldgen).
    @ModifyReturnValue(method = "getTopY", at = @At("RETURN"))
    private int structuresexpanded$templeSurface(int top, Heightmap.Type heightmap, int x, int z) {
        if (heightmap == Heightmap.Type.WORLD_SURFACE_WG || heightmap == Heightmap.Type.OCEAN_FLOOR_WG) {
            ChunkRegion region = (ChunkRegion) (Object) this;
            long chunk = ChunkPos.toLong(x >> 4, z >> 4);
            if (chunk != structuresexpanded$lastChunk) {
                List<BlockBox> found = structuresexpanded$temples.get(chunk);
                if (found == null) {
                    found = StructureClearance.templeBoxes(region, x >> 4, z >> 4);
                    structuresexpanded$temples.put(chunk, found);
                }
                structuresexpanded$lastChunk = chunk;
                structuresexpanded$lastTemples = found;
            }
            List<BlockBox> temples = structuresexpanded$lastTemples;
            if (!temples.isEmpty() && StructureClearance.onTempleRim(temples, x, z)) {
                return region.getTopY(heightmap == Heightmap.Type.WORLD_SURFACE_WG ? Heightmap.Type.WORLD_SURFACE : Heightmap.Type.OCEAN_FLOOR, x, z);
            }
        }
        return top;
    }
}
