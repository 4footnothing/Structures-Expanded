package fourfootnothing.structuresexpanded.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.mixin.world.PoolStructurePieceAccessor;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.structure.StructureLiquidSettings;
import net.minecraft.structure.StructurePiecesList;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiecesCollector;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.structure.pool.StructurePoolBasedGenerator;
import net.minecraft.structure.pool.alias.StructurePoolAliasBinding;
import net.minecraft.structure.pool.alias.StructurePoolAliasLookup;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.structure.DimensionPadding;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

// A jigsaw structure that only generates on dry, flat land. The pieces are laid out first so the check covers the
// structure's real (rotated) outline: every sampled column must be land (no water on top, nor within 3 blocks round the outline:
// it would stand in the structure or run into it) and the ground may not rise or fall more than max_height_variance blocks. The structure then sits at the outline's average ground height.
// project_start_to_heightmap unset: the bottom layer replaces the top ground block; set: it sits one higher, on the ground.
// crowded_biome_chance: in #structuresexpanded:crowded biomes (big, common ones like plains) only this share of spots is used.
// The roll is shared by every structure at a spot, so structures of one set that can appear there need the same value.
// floating: optional pieces placed in the air around the structure afterwards (see FloatingPieces).
// ground: optional groups of pieces set on the ground around it afterwards, in order (see GroundPieces).
// lush_surroundings: trees, moss and azaleas grown around it (see LushSurroundingsPiece).
// grass_surroundings: patches of grass over sand and gravel round it (see GrassSurroundings).
// ground_layer: the template layer that replaces the top ground block (layers under it stay buried), with the terrain round it
// blended to that layer instead of a block under it; overrides project_start_to_heightmap.
// ground_level_delta: the piece height the terrain round it blends to (vanilla's 1 pulls the ground up to the bottom layer, burying it; 0
// keeps the ground under it). Raising the structure alone can't do that: the ground just follows it up.
// search_radius: for structures placed once per ring slot (Copper Temple, ice spire): when the slot itself won't do, spots on a 16-block grid up to
// this far away are tried, nearest first; the first in its biome and flat enough is used.
// whole_biome: the outline's corners, edge middles and centre must all be in its biomes too, not just the start (the witches tree in swamps).
public final class FlatLandStructure extends Structure {

    private static final int SMALL = 16;  // outlines up to this wide are checked at every block
    private static final int MEDIUM = 32; // up to this wide at every second block (a 1-block puddle between samples flooded a graveyard)
    private static final int GRID = 8;    // bigger ones in about 9x9 columns
    private static final int WATER_MARGIN = 3; // columns this far round the outline are checked for water too
    private static final TagKey<Biome> CROWDED = TagKey.of(RegistryKeys.BIOME, Identifier.of("structuresexpanded", "crowded"));
    private static final long CROWDED_SALT = 7_342_819L;

    private final RegistryEntry<StructurePool> startPool;
    private final Optional<Identifier> startJigsawName;
    private final int size;
    private final boolean useExpansionHack;
    private final Optional<Heightmap.Type> projectStartToHeightmap;
    private final int maxDistanceFromCenter;
    private final List<StructurePoolAliasBinding> poolAliasBindings;
    private final int maxHeightVariance;
    private final float crowdedBiomeChance;
    private final Optional<FloatingPieces> floating;
    private final List<GroundPieces> ground;
    private final boolean lushSurroundings;
    private final boolean grassSurroundings;
    private final Optional<Integer> groundLayer;
    private final Optional<Integer> groundLevelDelta;
    private final int searchRadius;
    private final boolean wholeBiome;

    // ground_layer, ground_level_delta, search_radius and whole_biome share one entry (a codec group takes at most 16); the JSON keeps them as plain fields.
    private record Extra(Optional<Integer> groundLayer, Optional<Integer> groundLevelDelta, int searchRadius, boolean wholeBiome) {
        static final MapCodec<Extra> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.intRange(0, 64).optionalFieldOf("ground_layer").forGetter(Extra::groundLayer),
                Codec.intRange(0, 16).optionalFieldOf("ground_level_delta").forGetter(Extra::groundLevelDelta),
                Codec.intRange(0, 96).optionalFieldOf("search_radius", 0).forGetter(Extra::searchRadius),
                Codec.BOOL.optionalFieldOf("whole_biome", false).forGetter(Extra::wholeBiome)
        ).apply(instance, Extra::new));
    }

    public static final MapCodec<FlatLandStructure> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    configCodecBuilder(instance),
                    StructurePool.REGISTRY_CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
                    Identifier.CODEC.optionalFieldOf("start_jigsaw_name").forGetter(s -> s.startJigsawName),
                    Codec.intRange(0, 20).fieldOf("size").forGetter(s -> s.size),
                    Codec.BOOL.fieldOf("use_expansion_hack").forGetter(s -> s.useExpansionHack),
                    Heightmap.Type.CODEC.optionalFieldOf("project_start_to_heightmap").forGetter(s -> s.projectStartToHeightmap),
                    Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(s -> s.maxDistanceFromCenter),
                    Codec.list(StructurePoolAliasBinding.CODEC).optionalFieldOf("pool_aliases", List.of()).forGetter(s -> s.poolAliasBindings),
                    Codec.intRange(0, 64).fieldOf("max_height_variance").forGetter(s -> s.maxHeightVariance),
                    Codec.floatRange(0, 1).optionalFieldOf("crowded_biome_chance", 1F).forGetter(s -> s.crowdedBiomeChance),
                    FloatingPieces.CODEC.optionalFieldOf("floating").forGetter(s -> s.floating),
                    Codec.list(GroundPieces.CODEC).optionalFieldOf("ground", List.of()).forGetter(s -> s.ground),
                    Codec.BOOL.optionalFieldOf("lush_surroundings", false).forGetter(s -> s.lushSurroundings),
                    Codec.BOOL.optionalFieldOf("grass_surroundings", false).forGetter(s -> s.grassSurroundings),
                    Extra.CODEC.forGetter(s -> new Extra(s.groundLayer, s.groundLevelDelta, s.searchRadius, s.wholeBiome))
            ).apply(instance, FlatLandStructure::new)
    );

    public FlatLandStructure(Structure.Config config, RegistryEntry<StructurePool> startPool,
                             Optional<Identifier> startJigsawName, int size, boolean useExpansionHack,
                             Optional<Heightmap.Type> projectStartToHeightmap, int maxDistanceFromCenter,
                             List<StructurePoolAliasBinding> poolAliasBindings, int maxHeightVariance, float crowdedBiomeChance,
                             Optional<FloatingPieces> floating, List<GroundPieces> ground, boolean lushSurroundings, boolean grassSurroundings, Extra extra) {
        super(config);
        this.startPool = startPool;
        this.startJigsawName = startJigsawName;
        this.size = size;
        this.useExpansionHack = useExpansionHack;
        this.projectStartToHeightmap = projectStartToHeightmap;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.poolAliasBindings = poolAliasBindings;
        this.maxHeightVariance = maxHeightVariance;
        this.crowdedBiomeChance = crowdedBiomeChance;
        this.floating = floating;
        this.ground = ground;
        this.lushSurroundings = lushSurroundings;
        this.grassSurroundings = grassSurroundings;
        this.groundLayer = extra.groundLayer();
        this.groundLevelDelta = extra.groundLevelDelta();
        this.searchRadius = extra.searchRadius();
        this.wholeBiome = extra.wholeBiome();
    }

    @Override
    public Optional<StructurePosition> getStructurePosition(Structure.Context context) {
        ChunkPos chunkPos = context.chunkPos();
        BlockPos layoutPos = new BlockPos(chunkPos.getStartX(), 0, chunkPos.getStartZ());
        if (this.searchRadius == 0 && !biomeAllows(context, layoutPos)) {
            return Optional.empty(); // a searching structure checks the biome at each spot it tries
        }
        Optional<StructurePosition> layout = StructurePoolBasedGenerator.generate(
                context, this.startPool, this.startJigsawName, this.size, layoutPos,
                this.useExpansionHack, Optional.empty(), this.maxDistanceFromCenter,
                StructurePoolAliasLookup.create(this.poolAliasBindings, layoutPos, context.seed()),
                DimensionPadding.NONE,
                StructureLiquidSettings.APPLY_WATERLOGGING
        );
        if (layout.isEmpty()) {
            return Optional.empty();
        }
        StructurePiecesCollector pieces = layout.get().generate();
        BlockBox laidOut = pieces.getBoundingBox(), box = null;
        Integer flat = null;
        for (BlockPos offset : offsets(this.searchRadius)) {
            BlockBox moved = laidOut.offset(offset.getX(), 0, offset.getZ());
            if (this.searchRadius > 0 && (!inReach(moved, chunkPos) || !biomeAllows(context, moved.getCenter())) || this.wholeBiome && !inBiomeEverywhere(context, moved)) {
                continue;
            }
            flat = flatGround(context, moved);
            if (flat != null) {
                box = moved;
                break;
            }
        }
        if (flat == null) {
            return Optional.empty();
        }
        int ground = flat;
        int dx = box.getMinX() - laidOut.getMinX(), dz = box.getMinZ() - laidOut.getMinZ();
        if (dx != 0 || dz != 0) {
            pieces.toList().pieces().forEach(piece -> piece.translate(dx, 0, dz));
        }
        // Laid out with the bottom layer at y 0; move it so the bottom layer is at / just over the ground.
        int y = this.groundLayer.map(layer -> ground - layer).orElse(ground + (this.projectStartToHeightmap.isPresent() ? 1 : 0));
        // the terrain round it blends to the ground layer (its top ends at bottom + delta - 1: vanilla delta 1 buries the bottom layer)
        this.groundLayer.map(layer -> layer + 1).or(() -> this.groundLevelDelta).ifPresent(delta -> pieces.toList().pieces().forEach(piece -> {
            if (piece instanceof PoolStructurePiece pool) {
                ((PoolStructurePieceAccessor) pool).structuresexpanded$setGroundLevelDelta(delta);
            }
        }));
        pieces.shift(y);
        if (this.lushSurroundings) {
            // the floor the house really stands on (the layout puts the bottom layer one under y): built up to the natural ground it left a 1 high rim
            int floor = pieces.getBoundingBox().getMinY() + this.groundLayer.orElse(this.projectStartToHeightmap.isPresent() ? -1 : 0);
            pieces.addPiece(new LushSurroundingsPiece(pieces.getBoundingBox(), floor, context.seed() ^ chunkPos.toLong()));
        }
        this.floating.ifPresent(floating -> floating.addTo(context, pieces)); // not part of the flatness check
        List<BlockBox> taken = new ArrayList<>(List.of(box)); // only compared on x/z, so the unshifted outline does
        for (GroundPieces group : this.ground) {
            if (!group.addTo(context, pieces, box, taken)) {
                return Optional.empty();
            }
        }
        // a searching structure reports its centre: vanilla checks the biome there again (Structure.isBiomeValid), where the search looked
        BlockPos position = this.searchRadius > 0 ? new BlockPos(box.getCenter().getX(), ground, box.getCenter().getZ()) : layoutPos.add(dx, y, dz);
        return Optional.of(new StructurePosition(position, Either.right(pieces)));
    }

    // The cheap first check of a search (StructureMap.locate): false when it can't start at this chunk whatever the terrain (wrong biome or a skipped
    // crowded spot), so the search needn't lay anything out there. A searching structure looks round the chunk, so it may always.
    public boolean mayStart(Structure.Context context) {
        return this.searchRadius > 0 || biomeAllows(context, new BlockPos(context.chunkPos().getStartX(), 0, context.chunkPos().getStartZ()));
    }

    // (0, 0), then for a searching structure every 16-block step within the radius, nearest first.
    private static List<BlockPos> offsets(int radius) {
        List<BlockPos> offsets = new ArrayList<>();
        for (int x = -radius / 16 * 16; x <= radius; x += 16) {
            for (int z = -radius / 16 * 16; z <= radius; z += 16) {
                if (x * x + z * z <= radius * radius) {
                    offsets.add(new BlockPos(x, 0, z));
                }
            }
        }
        offsets.sort(Comparator.comparingInt(offset -> offset.getX() * offset.getX() + offset.getZ() * offset.getZ()));
        return offsets;
    }

    // Vanilla places a start's pieces only within 8 chunks of its chunk (blocks -128..143) and blends the terrain 12 past them: a box moved
    // further was cut at a chunk line.
    private static boolean inReach(BlockBox box, ChunkPos start) {
        return box.getMinX() >= start.getStartX() - 116 && box.getMaxX() <= start.getStartX() + 131
                && box.getMinZ() >= start.getStartZ() - 116 && box.getMaxZ() <= start.getStartZ() + 131;
    }

    // Wrong biome at the start, or a skipped spot in a crowded biome: stop before the layout and terrain checks (/locate tries every candidate spot).
    private boolean biomeAllows(Structure.Context context, BlockPos pos) {
        int y = context.chunkGenerator().getHeightInGround(pos.getX(), pos.getZ(), Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig());
        RegistryEntry<Biome> biome = context.biomeSource().getBiome(BiomeCoords.fromBlock(pos.getX()), BiomeCoords.fromBlock(y),
                BiomeCoords.fromBlock(pos.getZ()), context.noiseConfig().getMultiNoiseSampler());
        if (!context.biomePredicate().test(biome)) {
            return false;
        }
        if (this.crowdedBiomeChance >= 1 || !biome.isIn(CROWDED)) {
            return true;
        }
        ChunkRandom random = new ChunkRandom(new CheckedRandom(0L));
        random.setCarverSeed(context.seed() + CROWDED_SALT, context.chunkPos().x, context.chunkPos().z);
        return random.nextFloat() < this.crowdedBiomeChance;
    }

    // The outline's corners, edge middles and centre all in the structure's biomes.
    private static boolean inBiomeEverywhere(Structure.Context context, BlockBox box) {
        int[] xs = {box.getMinX(), box.getCenter().getX(), box.getMaxX()}, zs = {box.getMinZ(), box.getCenter().getZ(), box.getMaxZ()};
        for (int x : xs) {
            for (int z : zs) {
                int y = context.chunkGenerator().getHeightInGround(x, z, Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig());
                if (!context.biomePredicate().test(context.biomeSource().getBiome(BiomeCoords.fromBlock(x), BiomeCoords.fromBlock(y), BiomeCoords.fromBlock(z),
                        context.noiseConfig().getMultiNoiseSampler()))) {
                    return false;
                }
            }
        }
        return true;
    }

    // Average top-block height under the outline, or null if any sample is water or the ground isn't flat enough.
    // Corners and centre first (most bad spots fail there), then a grid: every block for small outlines, about 9x9 for big ones.
    private Integer flatGround(Structure.Context context, BlockBox box) {
        int width = Math.max(box.getBlockCountX(), box.getBlockCountZ());
        int step = width <= SMALL ? 1 : width <= MEDIUM ? 2 : MathHelper.ceilDiv(width, GRID);
        int[] range = {Integer.MAX_VALUE, Integer.MIN_VALUE};
        long[] total = {0, 0}; // sum, samples
        int[][] quick = {{box.getMinX(), box.getMinZ()}, {box.getMaxX(), box.getMinZ()}, {box.getMinX(), box.getMaxZ()},
                {box.getMaxX(), box.getMaxZ()}, {(box.getMinX() + box.getMaxX()) / 2, (box.getMinZ() + box.getMaxZ()) / 2}};
        for (int[] point : quick) {
            if (!sample(context, point[0], point[1], range, total)) {
                return null;
            }
        }
        int endX = box.getMaxX() + WATER_MARGIN, endZ = box.getMaxZ() + WATER_MARGIN;
        for (int x = box.getMinX() - WATER_MARGIN; ; x = Math.min(x + step, endX)) {
            for (int z = box.getMinZ() - WATER_MARGIN; ; z = Math.min(z + step, endZ)) {
                boolean inside = x >= box.getMinX() && x <= box.getMaxX() && z >= box.getMinZ() && z <= box.getMaxZ();
                if (inside ? !sample(context, x, z, range, total) : wet(context, x, z)) {
                    return null;
                }
                if (z == endZ) {
                    break;
                }
            }
            if (x == endX) {
                break;
            }
        }
        return (int) Math.round(total[0] / (double) total[1]);
    }

    // One column: false if water (or lava) is on top or the ground range now exceeds max_height_variance.
    private boolean sample(Structure.Context context, int x, int z, int[] range, long[] total) {
        ChunkGenerator generator = context.chunkGenerator();
        int surface = generator.getHeightInGround(x, z, Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig());
        int floor = generator.getHeightInGround(x, z, Heightmap.Type.OCEAN_FLOOR_WG, context.world(), context.noiseConfig());
        range[0] = Math.min(range[0], surface);
        range[1] = Math.max(range[1], surface);
        total[0] += surface;
        total[1]++;
        return surface == floor && range[1] - range[0] <= this.maxHeightVariance;
    }

    // Water (or lava) on top of this column.
    static boolean wet(Structure.Context context, int x, int z) {
        ChunkGenerator generator = context.chunkGenerator();
        return generator.getHeightInGround(x, z, Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig())
                != generator.getHeightInGround(x, z, Heightmap.Type.OCEAN_FLOOR_WG, context.world(), context.noiseConfig());
    }

    @Override
    public void postPlace(StructureWorldAccess world, StructureAccessor structureAccessor, ChunkGenerator chunkGenerator, Random random, BlockBox box,
                          ChunkPos chunkPos, StructurePiecesList pieces) {
        if (this.grassSurroundings) {
            GrassSurroundings.grow(world, random, box, pieces.getBoundingBox());
        }
        if (this.startPool.getKey().filter(pool -> pool.getValue().getPath().startsWith("log/")).isPresent()) {
            LogMushrooms.grow(world, random, box, pieces.getBoundingBox());
        }
    }

    @Override
    public StructureType<?> getType() {
        return ModStructureTypes.FLAT_LAND;
    }
}
