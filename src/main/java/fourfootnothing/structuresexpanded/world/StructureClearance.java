package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.mixin.world.SinglePoolElementAccessor;
import fourfootnothing.structuresexpanded.mixin.world.StructureTemplateAccessor;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.pool.SinglePoolElement;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

// Keeps worldgen trees from growing into (or being cut off by) Structures Expanded structures.
// The Copper Temple is the exception: its grass is meant to grow over like the jungle around it (ChunkRegionMixin), except the open
// middle, which is his arena.
public class StructureClearance {

    private static final int TREE_RADIUS = 5;  // how far a crown can spread from its trunk
    private static final int TREE_HEIGHT = 16;
    private static final int MARGIN = 1;       // extra gap around the structure
    private static final int BUILT_GAP = 1;    // blended structures: a clear column between a trunk and anything built, crowns reaching over it
    // Small structures that stand among the trees: only their built columns keep trees off, not their whole box (yards, the air round a ruin).
    private static final List<String> BLENDED = List.of("home/", "ruin/", "tent/", "well/", "watchtower/", "grave/");
    private static final Map<PoolStructurePiece, LongSet> BUILT = Collections.synchronizedMap(new WeakHashMap<>()); // piece -> its built columns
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
                if (region.isChunkLoaded(cx, cz) && touchesOurStructure(region, region.getChunk(cx, cz), structures, tree, origin, MARGIN)) {
                    return true;
                }
            }
        }
        return false;
    }

    // True if a feature this wide and tall at this spot (during world generation) would touch one of our structures (ice spikes and
    // ice patches on the ice spire, ore veins and stone blobs in any structure's stone, geodes). Not for the Copper Temple's grass exception.
    public static boolean blocksFeature(StructureWorldAccess world, BlockPos origin, int radius, int height) {
        return blocksFeature(world, origin, radius, height, MARGIN);
    }

    // margin: how far off the structure's pieces the feature stays (wheat fields: 0, right up to them).
    public static boolean blocksFeature(StructureWorldAccess world, BlockPos origin, int radius, int height, int margin) {
        if (!(world instanceof ChunkRegion region)) {
            return false;
        }
        BlockBox area = new BlockBox(origin.getX() - radius, origin.getY() - height, origin.getZ() - radius, origin.getX() + radius, origin.getY() + height, origin.getZ() + radius);
        Registry<Structure> structures = region.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        for (int cx = area.getMinX() >> 4; cx <= area.getMaxX() >> 4; cx++) {
            for (int cz = area.getMinZ() >> 4; cz <= area.getMaxZ() >> 4; cz++) {
                if (region.isChunkLoaded(cx, cz) && touchesOurStructure(region, region.getChunk(cx, cz), structures, area, null, margin)) {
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

    // The piece boxes of every structure (anyone's) reaching into this chunk; one whose start can't be read counts as the whole chunk.
    // Vanilla's underground ones (mineshafts, strongholds, ...) are left out: a creek seals the ground round its water, and a mineshaft
    // reaching a chunk (its start mostly out of reach) took the whole chunk, leaving gaps in the creeks.
    public static List<BlockBox> pieceBoxes(ChunkRegion region, ChunkPos chunk) {
        List<BlockBox> boxes = new ArrayList<>();
        Registry<Structure> registry = region.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        for (Map.Entry<Structure, LongSet> entry : region.getChunk(chunk.x, chunk.z).getStructureReferences().entrySet()) {
            Identifier id = registry.getId(entry.getKey());
            GenerationStep.Feature step = entry.getKey().getFeatureGenerationStep();
            if (id != null && id.getNamespace().equals("minecraft") && (step == GenerationStep.Feature.UNDERGROUND_STRUCTURES
                    || step == GenerationStep.Feature.STRONGHOLDS || step == GenerationStep.Feature.UNDERGROUND_DECORATION)) {
                continue;
            }
            for (long startChunk : entry.getValue()) {
                StructureStart start = getStart(region, startChunk, entry.getKey());
                if (start == null) {
                    boxes.add(new BlockBox(chunk.getStartX(), region.getBottomY(), chunk.getStartZ(), chunk.getEndX(), region.getTopYInclusive(), chunk.getEndZ()));
                } else {
                    start.getChildren().forEach(piece -> boxes.add(piece.getBoundingBox()));
                }
            }
        }
        return boxes;
    }

    // A chunk lists every structure whose bounds reach into it; check those bounds against the tree.
    // trunk: set for a tree, which may then grow in a blended structure's box, away from what is built there.
    private static boolean touchesOurStructure(ChunkRegion region, Chunk chunk, Registry<Structure> structures, BlockBox tree, BlockPos trunk, int margin) {
        for (Map.Entry<Structure, LongSet> entry : chunk.getStructureReferences().entrySet()) {
            Identifier id = structures.getId(entry.getKey());
            if (id == null || !id.getNamespace().equals("structuresexpanded") || id.getPath().startsWith("log/")) {
                continue; // fallen logs belong among trees, like vanilla's
            }
            boolean blended = trunk != null && BLENDED.stream().anyMatch(id.getPath()::startsWith);
            for (long startChunk : entry.getValue()) {
                StructureStart start = getStart(region, startChunk, entry.getKey());
                if (start == null) { // start not reachable from here: its boxes if it was made this session (airships reach far), else stay clear to be safe
                    List<BlockBox> boxes = KNOWN.get(new Known(entry.getKey(), startChunk));
                    if (boxes == null || boxes.stream().anyMatch(box -> box.expand(margin).intersects(tree))) {
                        return true;
                    }
                } else if (start.hasChildren() && touchesPiece(region, start, tree, blended ? trunk : null, margin)) {
                    return true;
                }
            }
        }
        return false;
    }

    // Piece boxes, not the start's box: that one also spans the open air between the dock tower and its balloons.
    private static boolean touchesPiece(ChunkRegion region, StructureStart start, BlockBox tree, BlockPos trunk, int margin) {
        for (StructurePiece piece : start.getChildren()) {
            if (trunk != null && piece instanceof PoolStructurePiece pool && pool.getPoolElement() instanceof SinglePoolElement ? builtNear(region, pool, trunk)
                    : piece.getBoundingBox().expand(margin).intersects(tree)) {
                return true;
            }
        }
        return false;
    }

    // Something built (a block with a shape, above the piece's ground layer) stands within BUILT_GAP columns of this trunk.
    private static boolean builtNear(ChunkRegion region, PoolStructurePiece piece, BlockPos trunk) {
        BlockBox box = piece.getBoundingBox();
        if (trunk.getX() < box.getMinX() - BUILT_GAP || trunk.getX() > box.getMaxX() + BUILT_GAP || trunk.getZ() < box.getMinZ() - BUILT_GAP || trunk.getZ() > box.getMaxZ() + BUILT_GAP) {
            return false;
        }
        LongSet built = BUILT.computeIfAbsent(piece, p -> builtColumns(region, p));
        for (int x = -BUILT_GAP; x <= BUILT_GAP; x++) {
            for (int z = -BUILT_GAP; z <= BUILT_GAP; z++) {
                if (built.contains(ChunkPos.toLong(trunk.getX() + x, trunk.getZ() + z))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static LongSet builtColumns(ChunkRegion region, PoolStructurePiece piece) {
        StructureTemplate template = ((SinglePoolElementAccessor) piece.getPoolElement()).structuresexpanded$getLocation()
                .map(region.toServerWorld().getStructureTemplateManager()::getTemplateOrBlank, Function.identity());
        LongSet built = new LongOpenHashSet();
        List<StructureTemplate.PalettedBlockInfoList> lists = ((StructureTemplateAccessor) template).structuresexpanded$getBlockInfoLists();
        if (!lists.isEmpty()) {
            for (StructureTemplate.StructureBlockInfo info : lists.getFirst().getAll()) {
                if (info.pos().getY() >= piece.getGroundLevelDelta() && !info.state().getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).isEmpty()) {
                    BlockPos at = StructureTemplate.transformAround(info.pos(), BlockMirror.NONE, piece.getRotation(), BlockPos.ORIGIN).add(piece.getPos());
                    built.add(ChunkPos.toLong(at.getX(), at.getZ()));
                }
            }
        }
        return built;
    }

    private record Known(Structure structure, long chunk) {
    }

    // shortcut: kept until the server stops, a few boxes per structure made; starts from before a restart aren't known (their chunks stay clear); drop a structure's boxes once its chunks are done if a long-running server's memory climbs.
    private static final Map<Known, List<BlockBox>> KNOWN = new ConcurrentHashMap<>();

    // Our structures' piece boxes as their start is made (ChunkGeneratorMixin), for chunks too far from the start to read it.
    public static void remember(Structure structure, ChunkPos pos, StructureStart start) {
        if (start.hasChildren()) {
            KNOWN.put(new Known(structure, pos.toLong()), start.getChildren().stream().map(StructurePiece::getBoundingBox).toList());
        }
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> KNOWN.clear()); // the next world has other starts
    }

    private static StructureStart getStart(ChunkRegion region, long packed, Structure structure) {
        int x = ChunkPos.getPackedX(packed), z = ChunkPos.getPackedZ(packed);
        if (!region.isChunkLoaded(x, z)) {
            return null; // outside the region getChunk throws, after building a whole crash report (slow: big structures hit it in every chunk)
        }
        try {
            Chunk chunk = region.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS, false);
            return chunk == null ? null : chunk.getStructureStart(structure);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
