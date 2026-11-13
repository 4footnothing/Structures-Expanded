package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Keeps worldgen trees from growing into (or being cut off by) Structures Expanded structures.
// The Copper Temple is the exception: its grass is meant to grow over like the jungle around it (ChunkRegionMixin), except the open
// middle, which is his arena.
public class StructureClearance {

    private static final int TREE_RADIUS = 5;  // how far a crown can spread from its trunk
    private static final int TREE_HEIGHT = 16;
    private static final int MARGIN = 1;       // extra gap around the structure
    private static final int HOME_INSET = 4;   // homes: trunks may stand 2 blocks off the yard, crowns reaching over its edge
    private static final int TEMPLE_ARENA_INSET = 8; // the open middle starts this far in from the temple's sides
    private static final int TEMPLE_SIZE = 48;       // the temple's templates are this wide and long
    private static final RegistryKey<Structure> COPPER_TEMPLE = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("copper_temple"));
    private static final ThreadLocal<Boolean> ALLOWED = ThreadLocal.withInitial(() -> false);

    // Trees a structure grows on purpose (LushSurroundingsPiece) aren't kept out.
    public static void allowing(Runnable grow) {
        ALLOWED.set(true);
        try {
            grow.run();
        } finally {
            ALLOWED.set(false);
        }
    }

    // True if a tree at this spot (during world generation) could overlap one of our structures. Saplings are never blocked.
    public static boolean blocksTree(StructureWorldAccess world, BlockPos origin) {
        if (ALLOWED.get() || !(world instanceof ChunkRegion region) || growsOnTemple(region, origin.getX(), origin.getZ())) {
            return false;
        }
        BlockBox tree = new BlockBox(origin.getX() - TREE_RADIUS, origin.getY(), origin.getZ() - TREE_RADIUS,
                origin.getX() + TREE_RADIUS, origin.getY() + TREE_HEIGHT, origin.getZ() + TREE_RADIUS);
        Registry<Structure> structures = region.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        for (int cx = tree.getMinX() >> 4; cx <= tree.getMaxX() >> 4; cx++) {
            for (int cz = tree.getMinZ() >> 4; cz <= tree.getMaxZ() >> 4; cz++) {
                if (region.isChunkLoaded(cx, cz) && touchesOurStructure(region, region.getChunk(cx, cz), structures, tree, HOME_INSET)) {
                    return true;
                }
            }
        }
        return false;
    }

    // True if a feature this wide and tall at this spot (during world generation) would touch one of our structures (ice spikes and
    // ice patches on the ice spire, ore veins and stone blobs in any structure's stone, geodes). Not for the Copper Temple's grass exception.
    public static boolean blocksFeature(StructureWorldAccess world, BlockPos origin, int radius, int height) {
        if (!(world instanceof ChunkRegion region)) {
            return false;
        }
        BlockBox area = new BlockBox(origin.getX() - radius, origin.getY() - height, origin.getZ() - radius, origin.getX() + radius, origin.getY() + height, origin.getZ() + radius);
        Registry<Structure> structures = region.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        for (int cx = area.getMinX() >> 4; cx <= area.getMaxX() >> 4; cx++) {
            for (int cz = area.getMinZ() >> 4; cz <= area.getMaxZ() >> 4; cz++) {
                if (region.isChunkLoaded(cx, cz) && touchesOurStructure(region, region.getChunk(cx, cz), structures, area, 0)) {
                    return true;
                }
            }
        }
        return false;
    }

    // A spot in the temple's templates (their own coordinates) lies in its open middle.
    public static boolean inTempleArena(BlockPos template) {
        int end = TEMPLE_SIZE - TEMPLE_ARENA_INSET;
        return template.getX() >= TEMPLE_ARENA_INSET && template.getX() < end && template.getZ() >= TEMPLE_ARENA_INSET && template.getZ() < end;
    }

    // This column is on a Copper Temple, outside its open middle.
    public static boolean growsOnTemple(ChunkRegion region, int x, int z) {
        return onTempleRim(templeBoxes(region, x >> 4, z >> 4), x, z);
    }

    // The Copper Temple pieces reaching into this chunk (empty for nearly every chunk). ChunkRegionMixin keeps them per chunk for its
    // region: plants and ores ask for the ground height many times a chunk.
    public static List<BlockBox> templeBoxes(ChunkRegion region, int chunkX, int chunkZ) {
        Map<Structure, LongSet> references = region.getChunk(chunkX, chunkZ).getStructureReferences();
        if (references.isEmpty()) {
            return List.of();
        }
        Structure temple = region.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(COPPER_TEMPLE);
        LongSet starts = references.get(temple);
        if (starts == null) {
            return List.of();
        }
        List<BlockBox> boxes = new ArrayList<>();
        for (long startChunk : starts) {
            StructureStart start = getStart(region, startChunk, temple);
            if (start != null) {
                start.getChildren().forEach(piece -> boxes.add(piece.getBoundingBox()));
            }
        }
        return boxes;
    }

    // On one of these temple pieces, outside its open middle (the first piece the column is in decides).
    public static boolean onTempleRim(List<BlockBox> boxes, int x, int z) {
        for (BlockBox box : boxes) {
            if (x >= box.getMinX() && x <= box.getMaxX() && z >= box.getMinZ() && z <= box.getMaxZ()) {
                return x < box.getMinX() + TEMPLE_ARENA_INSET || x > box.getMaxX() - TEMPLE_ARENA_INSET
                        || z < box.getMinZ() + TEMPLE_ARENA_INSET || z > box.getMaxZ() - TEMPLE_ARENA_INSET;
            }
        }
        return false;
    }

    // A chunk lists every structure whose bounds reach into it; check those bounds against the tree.
    // homeInset: how far the area shrinks (sides only) against homes, so trees grow round them like round anything else.
    private static boolean touchesOurStructure(ChunkRegion region, Chunk chunk, Registry<Structure> structures, BlockBox tree, int homeInset) {
        for (Map.Entry<Structure, LongSet> entry : chunk.getStructureReferences().entrySet()) {
            Identifier id = structures.getId(entry.getKey());
            if (id == null || !id.getNamespace().equals("structuresexpanded") || id.getPath().startsWith("log/")) {
                continue; // fallen logs belong among trees, like vanilla's
            }
            int inset = id.getPath().startsWith("homes/") ? homeInset : 0;
            BlockBox area = new BlockBox(tree.getMinX() + inset, tree.getMinY(), tree.getMinZ() + inset, tree.getMaxX() - inset, tree.getMaxY(), tree.getMaxZ() - inset);
            for (long startChunk : entry.getValue()) {
                StructureStart start = getStart(region, startChunk, entry.getKey());
                if (start == null || (start.hasChildren() && touchesPiece(start, area, inset > 0 ? 0 : MARGIN))) {
                    return true; // start not reachable from here: stay clear to be safe
                }
            }
        }
        return false;
    }

    // Piece boxes, not the start's box: that one also spans the open air between the dock tower and its balloons.
    private static boolean touchesPiece(StructureStart start, BlockBox tree, int margin) {
        for (StructurePiece piece : start.getChildren()) {
            if (piece.getBoundingBox().expand(margin).intersects(tree)) {
                return true;
            }
        }
        return false;
    }

    private static StructureStart getStart(ChunkRegion region, long packed, Structure structure) {
        try {
            Chunk chunk = region.getChunk(ChunkPos.getPackedX(packed), ChunkPos.getPackedZ(packed), ChunkStatus.STRUCTURE_STARTS, false);
            return chunk == null ? null : chunk.getStructureStart(structure);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
