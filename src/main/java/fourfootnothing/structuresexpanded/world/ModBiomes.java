package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.registry.RegistryEntryLookup;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import net.minecraft.world.gen.densityfunction.DensityFunction;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Our biomes (data/.../worldgen/biome). Vanilla picks biomes from climate noise, where a small, rare biome can't be asked for, so they
// are laid over its pick instead (MultiNoiseBiomeSourceMixin), first the surface biome of the column, then a cave biome under it:
// - montane jungle, alpine taiga, stony flats, coloured badlands: the footprints of our landforms (Mountains), top to
//   bottom; vanilla's jungle on the montane's foothills where they stand over the land round them (not over rivers, beaches or the sea).
// - lava pools (the stony flats' JSON without plants, the hot springs from LavaPoolsFeature): blobs of radius 10-14 in 0.85 of the 64-block
//   cells, in fields where a slow noise is high, the blob's middle within 0.72 of a stony flats' radius on flat ground: clusters of springs.
// - dense forest, dense taiga, savanna grassland: slices of vanilla's own climate inside its forest / taiga / savanna, as a biome mod adds
//   biomes to the climate table, so their edges follow the same humidity contours as vanilla's biomes (weirdness left alone: its 0 is
//   where rivers run, slices by it hugged one bank): dense forest (forest's JSON, 48 tree tries a chunk) the humid side of forest
//   (humidity over 0.06, towards birch / taiga / jungle); dense taiga (taiga's JSON, 40 tries) the humid part of the temperate taiga
//   (over 0.23, towards old growth spruce); savanna grassland (savanna's JSON without trees, SavannaGrassFeature's grass) the driest
//   savanna (the dry end of vanilla's driest humidity band, under -0.5); cold plains (plains' JSON with taiga's grass colour, its own
//   plants) all of vanilla's plains in the cold temperature band (under -0.15, where its taigas are).
// - oasis (desert's JSON, the pool from OasisFeature): blobs of radius 13-19 in 0.4 of the 384-block cells, over desert, at the surface.
// - creek (river's JSON, cut by CreekFeature): along the Creeks lines (they run downhill into rivers and lakes) over any land but our
//   landforms, at the surface.
// - cave biomes, at the depths vanilla's cave biomes use (where there isn't one of those): desert caves under desert / oasis and red desert
//   caves under the badlands, blobs of radius 16-32 in 0.45 of the 288-block cells, block y -16 and up (DesertCaveFeature fades them out
//   below y 8); webbed caves elsewhere, radius 12-24
//   in a quarter of the 320-block cells.
// - lush tops: copies of swamp, mangrove swamp and the three jungles (same JSON, named Lush Tops) at the surface where vanilla would put
//   lush caves under the column (its own pick with the depth moved into the caves' range), over any of them, ours laid over them included.
public final class ModBiomes {

    public static final RegistryKey<Biome> DENSE_FOREST = key("dense_forest"), WEBBED_CAVES = key("webbed_caves"), MONTANE_JUNGLE = key("montane_jungle"),
            ALPINE_TAIGA = key("alpine_taiga"), OASIS = key("oasis"), DENSE_TAIGA = key("dense_taiga"), STONE_FLATS = key("stony_flats"),
            COLOURED_BADLANDS = key("coloured_badlands"), CREEK = key("creek"), DESERT_CAVES = key("desert_caves"), RED_DESERT_CAVES = key("red_desert_caves"),
            SAVANNA_GRASSLAND = key("savanna_grassland"), LAVA_POOLS = key("lava_pools"), COLD_PLAINS = key("cold_plains");
    // parent -> its Lush Tops copy
    public static final Map<RegistryKey<Biome>, RegistryKey<Biome>> LUSH_TOPS = Stream.of(BiomeKeys.SWAMP, BiomeKeys.MANGROVE_SWAMP, BiomeKeys.JUNGLE, BiomeKeys.SPARSE_JUNGLE,
            BiomeKeys.BAMBOO_JUNGLE).collect(Collectors.toUnmodifiableMap(parent -> parent, parent -> key("lush_tops_" + parent.getValue().getPath())));
    private static final List<RegistryKey<Biome>> OURS = List.of(DENSE_FOREST, WEBBED_CAVES, MONTANE_JUNGLE, ALPINE_TAIGA, OASIS, DENSE_TAIGA, STONE_FLATS,
            COLOURED_BADLANDS, CREEK, DESERT_CAVES, RED_DESERT_CAVES, SAVANNA_GRASSLAND, LAVA_POOLS, COLD_PLAINS);
    private static final List<RegistryKey<Biome>> ALL_OURS = Stream.concat(OURS.stream(), LUSH_TOPS.values().stream()).toList();
    private static final List<RegistryKey<Biome>> BORROWED = List.of(BiomeKeys.JUNGLE); // vanilla's, laid over other spots too
    private static final Map<Mountains.Kind, RegistryKey<Biome>> LANDFORMS = Map.of(Mountains.Kind.MONTANE_JUNGLE, MONTANE_JUNGLE, Mountains.Kind.ALPINE_TAIGA, ALPINE_TAIGA, Mountains.Kind.STONE_FLATS, STONE_FLATS, Mountains.Kind.COLOURED_BADLANDS, COLOURED_BADLANDS);
    private static final Set<RegistryKey<Biome>> BADLANDS = Set.of(BiomeKeys.BADLANDS, BiomeKeys.ERODED_BADLANDS, BiomeKeys.WOODED_BADLANDS, COLOURED_BADLANDS);
    private static final long CAVES_SALT = 0x3EBBEDCAL, OASIS_SALT = 0x0A515L, DESERT_CAVES_SALT = 0xDE5E27L, LAVA_SALT = 0x1A7A9L;
    private static final int FOOTHILL_RISE = 3; // the foothills are jungle where they stand this much over vanilla's ground
    private static final SimplexNoiseSampler FIELDS = new SimplexNoiseSampler(new CheckedRandom(0xF1E1DL)); // where springs cluster
    private static final double FIELD_SCALE = 200, FIELD_LEVEL = 0.2;
    private static final int OASIS_CELL = 384, OASIS_MIN = 13, OASIS_MAX = 19;
    private static final float OASIS_CHANCE = 0.4F, LAVA_CHANCE = 0.85F;
    public static final int LAVA_CELL = 64; // lines up with chunks (LavaPoolsFeature)
    private static final int LAVA_MIN = 10, LAVA_MAX = 14;
    private static final double LAVA_RIM = 0.72; // the blob's middle this far out in the flats at most (their biome ends at 0.8)
    private static final long CAVE_TOP = MultiNoiseUtil.toLong(0.2F), CAVE_BOTTOM = MultiNoiseUtil.toLong(0.9F); // the depth range of lush and dripstone caves
    private static final long CAVE_MIDDLE = MultiNoiseUtil.toLong(0.55F); // where lush tops ask vanilla what lies below
    private static final int DRY_BOTTOM = -16; // the desert caves' lowest block
    private static final int SURFACE = 16; // a landform's biome reaches this far under its ground over vanilla's cave biomes
    public static final ThreadLocal<Boolean> NO_CREEKS = ThreadLocal.withInitial(() -> false); // the ring structure search (StructurePlacementCalculatorMixin): tracing creeks there took ~15 s of a world load
    private static final double GRASSLAND_HUMIDITY = -0.535; // the driest savanna: 60% of what -0.5 gave (measured, Dec 5)
    private static final int CREEK_MARGIN = 2; // the biome reaches this far past the water, so the cell holding a creek's edge is a creek cell
    private static volatile long seed;
    private static final Map<Long, Boolean> OASES = new ConcurrentHashMap<>(); // whether each oasis lies wholly on inland desert
    private static final Map<Long, Boolean> FLAT_SPRINGS = new ConcurrentHashMap<>(); // whether each spring's ground is flat
    private static final int SPRING_SLOPE = 3; // a spring's ground rises or falls at most this much round it

    // One biome source's entries of our biomes and the borrowed vanilla ones (missing: not in its registry).
    public record Entries(Map<RegistryKey<Biome>, RegistryEntry<Biome>> biomes) {

        public static final Entries NONE = new Entries(Map.of());

        public Entries(RegistryEntryLookup<Biome> lookup) {
            this(entries(lookup));
        }

        private static Map<RegistryKey<Biome>, RegistryEntry<Biome>> entries(RegistryEntryLookup<Biome> lookup) {
            Map<RegistryKey<Biome>, RegistryEntry<Biome>> map = new HashMap<>();
            Stream.concat(ALL_OURS.stream(), BORROWED.stream()).forEach(key -> lookup.getOptional(key).ifPresent(entry -> map.put(key, entry)));
            return Map.copyOf(map);
        }

        @Nullable
        RegistryEntry<Biome> get(RegistryKey<Biome> key) {
            return biomes.get(key);
        }

        public Stream<RegistryEntry<Biome>> stream() {
            return biomes.entrySet().stream().filter(entry -> ALL_OURS.contains(entry.getKey())).map(Map.Entry::getValue); // ours: the source has vanilla's
        }
    }

    private static RegistryKey<Biome> key(String name) {
        return RegistryKey.of(RegistryKeys.BIOME, Structuresexpanded.id(name));
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> seed = server.getSaveProperties().getGeneratorOptions().getSeed());
    }

    // Vanilla's biome for this spot (biome coordinates), or ours laid over it. vanilla: the source's own pick for a climate point.
    public static RegistryEntry<Biome> replace(RegistryEntry<Biome> biome, int x, int y, int z, MultiNoiseUtil.MultiNoiseSampler noise, Entries ours,
                                              Function<MultiNoiseUtil.NoiseValuePoint, RegistryEntry<Biome>> vanilla) {
        if (ours == Entries.NONE || !biome.isIn(BiomeTags.IS_OVERWORLD)) {
            return biome;
        }
        boolean cave = biome.matchesKey(BiomeKeys.LUSH_CAVES) || biome.matchesKey(BiomeKeys.DRIPSTONE_CAVES) || biome.matchesKey(BiomeKeys.DEEP_DARK);
        int blockX = (x << 2) + 2, blockZ = (z << 2) + 2; // the cell's middle
        RegistryEntry<Biome> surface = biome;
        Mountains.Mountain mountain = Mountains.at(seed, noise.temperature(), noise.humidity(), noise.continentalness(), noise.erosion(), noise.depth(), noise.weirdness(), blockX, blockZ);
        RegistryEntry<Biome> landform = mountain != null && mountain.covers(blockX, blockZ) ? ours.get(LANDFORMS.get(mountain.kind())) : null;
        if (cave && (landform == null || (y << 2) < mountain.height(blockX, blockZ) - SURFACE)) {
            return biome; // vanilla's caves, but not at a landform's ground (the stony flats stand where vanilla had hills, so it thinks that's underground)
        }
        if (landform != null) {
            Blob lava = landform == ours.get(STONE_FLATS) && ours.get(LAVA_POOLS) != null ? lavaPools(blockX, blockZ, noise) : null;
            surface = lava != null && lava.ratio(blockX, blockZ) <= 1 ? ours.get(LAVA_POOLS) : landform;
        } else if (mountain != null && ours.get(BiomeKeys.JUNGLE) != null && mountain.foothills(blockX, blockZ) && !biome.isIn(BiomeTags.IS_OCEAN)
                && !biome.isIn(BiomeTags.IS_RIVER) && !biome.isIn(BiomeTags.IS_BEACH)
                && mountain.height(blockX, blockZ) > 64 + 128 * noise.depth().sample(new DensityFunction.UnblendedNoisePos(blockX, 64, blockZ)) + FOOTHILL_RISE) {
            surface = ours.get(BiomeKeys.JUNGLE);
        } else if (biome.matchesKey(BiomeKeys.FOREST) || biome.matchesKey(BiomeKeys.TAIGA) || biome.matchesKey(BiomeKeys.SAVANNA) || biome.matchesKey(BiomeKeys.PLAINS)) {
            DensityFunction.NoisePos at = new DensityFunction.UnblendedNoisePos(x << 2, y << 2, z << 2); // where vanilla sampled its climate
            double humidity = noise.humidity().sample(at);
            RegistryKey<Biome> slice = biome.matchesKey(BiomeKeys.FOREST) ? humidity > 0.06 ? DENSE_FOREST : null
                    : biome.matchesKey(BiomeKeys.TAIGA) ? humidity > 0.23 && noise.temperature().sample(at) > -0.45 ? DENSE_TAIGA : null
                    : biome.matchesKey(BiomeKeys.PLAINS) ? noise.temperature().sample(at) < -0.15 ? COLD_PLAINS : null
                    : humidity < GRASSLAND_HUMIDITY ? SAVANNA_GRASSLAND : null;
            if (slice != null && ours.get(slice) != null) {
                surface = ours.get(slice);
            }
        }
        boolean desert = surface.matchesKey(BiomeKeys.DESERT), badlands = in(surface, BADLANDS);
        Blob oasisBlob = desert && ours.get(OASIS) != null ? oasis(blockX, blockZ, noise) : null; // the cell's middle, as OasisFeature measures
        boolean oasis = oasisBlob != null && oasisBlob.ratio(blockX, blockZ) <= 1;
        Creeks.Land land = landform == null && ours.get(CREEK) != null && !NO_CREEKS.get() && !surface.isIn(BiomeTags.IS_OCEAN) && !surface.isIn(BiomeTags.IS_RIVER)
                ? new Creeks.Land(seed, noise.depth(), noise.temperature(), noise.humidity(), noise.continentalness(), noise.erosion(), noise.weirdness()) : null;
        Creeks.Hit hit = land == null ? Creeks.Hit.NONE : Creeks.find(land, blockX, blockZ);
        boolean creek = hit.halfWidth() >= 0.5 && hit.distance() < hit.halfWidth() + CREEK_MARGIN;
        boolean dry = (desert || badlands) && y >= DRY_BOTTOM >> 2 && ours.get(desert ? DESERT_CAVES : RED_DESERT_CAVES) != null
                && inBlob(seed ^ DESERT_CAVES_SALT ^ (desert ? 0 : 1), x << 2, z << 2, 288, 0.45F, 16, 32);
        boolean webbed = !dry && ours.get(WEBBED_CAVES) != null && inBlob(seed ^ CAVES_SALT, x << 2, z << 2, 320, 0.25F, 12, 24);
        RegistryEntry<Biome> lushTop = surface.getKey().map(LUSH_TOPS::get).map(ours::get).orElse(null);
        if (!(oasis || creek || dry || webbed || lushTop != null)) {
            return surface;
        }
        MultiNoiseUtil.NoiseValuePoint point = noise.sample(x, y, z);
        long depth = point.depth();
        if (depth < CAVE_TOP) {
            if (oasis) {
                return ours.get(OASIS);
            }
            if (creek) {
                return ours.get(CREEK);
            }
            return lushTop != null && vanilla.apply(new MultiNoiseUtil.NoiseValuePoint(point.temperatureNoise(), point.humidityNoise(),
                    point.continentalnessNoise(), point.erosionNoise(), CAVE_MIDDLE, point.weirdnessNoise())).matchesKey(BiomeKeys.LUSH_CAVES) ? lushTop : surface;
        }
        if (dry) {
            return ours.get(desert ? DESERT_CAVES : RED_DESERT_CAVES);
        }
        return webbed && depth <= CAVE_BOTTOM ? ours.get(WEBBED_CAVES) : surface;
    }

    public static boolean in(RegistryEntry<Biome> biome, Set<RegistryKey<Biome>> keys) {
        return biome.getKey().map(keys::contains).orElse(false);
    }

    // The oasis of this block column's grid cell, or null: none there, or not all inland desert (its middle and 12 points just past its rim
    // hot, inland and over sea level by vanilla's climate and height estimate), so it never runs onto the sea or out of the desert.
    @Nullable
    public static Blob oasis(int x, int z, MultiNoiseUtil.MultiNoiseSampler noise) {
        Blob blob = blob(seed ^ OASIS_SALT, x, z, OASIS_CELL, OASIS_CHANCE, OASIS_MIN, OASIS_MAX);
        if (blob == null) {
            return null;
        }
        long key = blob.hash();
        Boolean dry = OASES.get(key);
        if (dry == null) {
            if (OASES.size() > 4096) {
                OASES.clear();
            }
            dry = inland(blob.x(), blob.z(), noise);
            for (int i = 0; i < 12 && dry; i++) {
                double angle = i * Math.PI / 6, reach = blob.radius() * 1.4;
                dry = inland(blob.x() + (int) (Math.cos(angle) * reach), blob.z() + (int) (Math.sin(angle) * reach), noise);
            }
            OASES.put(key, dry);
        }
        return dry ? blob : null;
    }

    // The lava pools of this block column's grid cell, or null: none there, outside the springs' fields, the blob's middle not well inside a
    // stony flats, or not on flat ground.
    @Nullable
    public static Blob lavaPools(int x, int z, MultiNoiseUtil.MultiNoiseSampler noise) {
        Blob blob = blob(seed ^ LAVA_SALT, x, z, LAVA_CELL, LAVA_CHANCE, LAVA_MIN, LAVA_MAX);
        if (blob == null) {
            return null;
        }
        Mountains.Mountain flats = Mountains.at(seed, noise.temperature(), noise.humidity(), noise.continentalness(), noise.erosion(), noise.depth(), noise.weirdness(), blob.x(), blob.z());
        double shift = (seed >>> 44) / 64.0; // each world its own fields
        if (FIELDS.sample(blob.x() / FIELD_SCALE + shift, blob.z() / FIELD_SCALE - shift) < FIELD_LEVEL) {
            return null;
        }
        return flats != null && flats.kind() == Mountains.Kind.STONE_FLATS && flats.rim(blob.x(), blob.z()) < LAVA_RIM && flat(blob) ? blob : null;
    }

    // The real ground at a spring's middle and 8 points just past its biome's rim lies within SPRING_SLOPE (not sunk into the hills the
    // flats' outer part keeps). Without the terrain (no overworld loaded yet) it counts as flat.
    private static boolean flat(Blob blob) {
        Boolean flat = FLAT_SPRINGS.get(blob.hash());
        if (flat == null) {
            MountainDensity terrain = MountainDensity.of(seed);
            if (terrain == null) {
                return true;
            }
            if (FLAT_SPRINGS.size() > 4096) {
                FLAT_SPRINGS.clear();
            }
            int middle = terrain.ground(blob.x(), blob.z());
            flat = true;
            for (int i = 0; i < 8 && flat; i++) {
                double angle = i * Math.PI / 4, reach = blob.radius() * 1.3;
                flat = Math.abs(terrain.ground(blob.x() + (int) (Math.cos(angle) * reach), blob.z() + (int) (Math.sin(angle) * reach)) - middle) <= SPRING_SLOPE;
            }
            FLAT_SPRINGS.put(blob.hash(), flat);
        }
        return flat;
    }

    private static boolean inland(int x, int z, MultiNoiseUtil.MultiNoiseSampler noise) {
        DensityFunction.NoisePos pos = new DensityFunction.UnblendedNoisePos(x, 64, z);
        return noise.temperature().sample(pos) > 0.55 && noise.continentalness().sample(pos) >= -0.11 && 64 + 128 * noise.depth().sample(pos) >= 64;
    }

    // The world's seed, for features that lay out the same shapes as the biomes (CreekFeature).
    public static long seed() {
        return seed;
    }

    // This block column lies in its grid cell's blob (if the cell has one).
    private static boolean inBlob(long seed, int x, int z, int cell, float chance, int minRadius, int maxRadius) {
        Blob blob = blob(seed, x, z, cell, chance, minRadius, maxRadius);
        return blob != null && blob.ratio(x, z) <= 1;
    }

    // A grid cell's blob: a circle whose rim waves in and out by a fifth, kept inside the cell. Null if the cell has none.
    @Nullable
    private static Blob blob(long seed, int x, int z, int cell, float chance, int minRadius, int maxRadius) {
        int cellX = Math.floorDiv(x, cell), cellZ = Math.floorDiv(z, cell);
        long hash = seed ^ cellX * 341873128712L ^ cellZ * 132897987541L; // then splitmix64's finish
        hash = (hash ^ hash >>> 30) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ hash >>> 27) * 0x94D049BB133111EBL;
        hash ^= hash >>> 31;
        if ((hash & 0xFFFF) >= chance * 0x10000) {
            return null;
        }
        int radius = minRadius + (int) ((hash >>> 16 & 0xFFFF) * (maxRadius - minRadius + 1) >> 16);
        int margin = maxRadius * 5 / 4, room = cell - 2 * margin;
        return new Blob(cellX * cell + margin + (int) ((hash >>> 32 & 0xFFFF) * room >> 16), cellZ * cell + margin + (int) ((hash >>> 48 & 0xFFFF) * room >> 16), radius, hash);
    }

    public record Blob(int x, int z, int radius, long hash) {

        // Distance from the middle over the (wavy) radius: 0 in the middle, 1 at the rim; MAX_VALUE well outside.
        public double ratio(int blockX, int blockZ) {
            double dx = blockX - x, dz = blockZ - z, distance = dx * dx + dz * dz;
            return distance > radius * radius * 1.44 ? Double.MAX_VALUE : Math.sqrt(distance) / (radius * (1 + 0.2 * Math.sin(Math.atan2(dz, dx) * 3 + (hash & 7))));
        }
    }
}
