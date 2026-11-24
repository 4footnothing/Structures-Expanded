package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.registry.RegistryEntryLookup;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

// Our biomes (data/.../worldgen/biome). Vanilla picks biomes from climate noise, where a small, rare biome can't be asked for, so they
// are laid over its pick instead (MultiNoiseBiomeSourceMixin), first the surface biome of the column, then a cave biome under it:
// - montane jungle, alpine taiga, stone flats, coloured badlands: the footprints of our landforms (Mountains), top to bottom.
// - dense forest / dense taiga (forest's / taiga's JSON with 48 / 40 tree tries a chunk): round blobs with a wavy rim on a seeded grid,
//   at most one per cell, radius 60-130 in about a third of the 448-block cells, only where vanilla has forest / taiga.
// - oasis (desert's JSON, the pool from OasisFeature): blobs of radius 13-19 in 0.4 of the 384-block cells, over desert, at the surface.
// - creek (river's JSON, cut by CreekFeature): along the Creeks line over plains, forests, taigas, savanna and meadow, at the surface.
// - cave biomes, at the depths vanilla's cave biomes use (where there isn't one of those): desert caves under desert / oasis and red desert
//   caves under the badlands, blobs of radius 16-32 in 0.45 of the 288-block cells, block y 0 and up; webbed caves elsewhere, radius 12-24
//   in a quarter of the 320-block cells.
public final class ModBiomes {

    public static final RegistryKey<Biome> DENSE_FOREST = key("dense_forest"), WEBBED_CAVES = key("webbed_caves"), MONTANE_JUNGLE = key("montane_jungle"),
            ALPINE_TAIGA = key("alpine_taiga"), OASIS = key("oasis"), DENSE_TAIGA = key("dense_taiga"), STONE_FLATS = key("stone_flats"),
            COLOURED_BADLANDS = key("coloured_badlands"), CREEK = key("creek"), DESERT_CAVES = key("desert_caves"), RED_DESERT_CAVES = key("red_desert_caves");
    private static final List<RegistryKey<Biome>> OURS = List.of(DENSE_FOREST, WEBBED_CAVES, MONTANE_JUNGLE, ALPINE_TAIGA, OASIS, DENSE_TAIGA, STONE_FLATS,
            COLOURED_BADLANDS, CREEK, DESERT_CAVES, RED_DESERT_CAVES);
    private static final Map<Mountains.Kind, RegistryKey<Biome>> LANDFORMS = Map.of(Mountains.Kind.MONTANE_JUNGLE, MONTANE_JUNGLE, Mountains.Kind.ALPINE_TAIGA, ALPINE_TAIGA,
            Mountains.Kind.STONE_FLATS, STONE_FLATS, Mountains.Kind.COLOURED_BADLANDS, COLOURED_BADLANDS);
    public static final Set<RegistryKey<Biome>> CREEK_HOSTS = Set.of(BiomeKeys.PLAINS, BiomeKeys.SUNFLOWER_PLAINS, BiomeKeys.MEADOW, BiomeKeys.FOREST, BiomeKeys.FLOWER_FOREST,
            BiomeKeys.BIRCH_FOREST, BiomeKeys.OLD_GROWTH_BIRCH_FOREST, BiomeKeys.DARK_FOREST, BiomeKeys.TAIGA, BiomeKeys.OLD_GROWTH_PINE_TAIGA,
            BiomeKeys.OLD_GROWTH_SPRUCE_TAIGA, BiomeKeys.SAVANNA, DENSE_FOREST, DENSE_TAIGA);
    private static final Set<RegistryKey<Biome>> BADLANDS = Set.of(BiomeKeys.BADLANDS, BiomeKeys.ERODED_BADLANDS, BiomeKeys.WOODED_BADLANDS, COLOURED_BADLANDS);
    private static final long FOREST_SALT = 0x5DE7F0E5L, TAIGA_SALT = 0x7A16AL, CAVES_SALT = 0x3EBBEDCAL, OASIS_SALT = 0x0A515L, DESERT_CAVES_SALT = 0xDE5E27L;
    private static final int OASIS_CELL = 384, OASIS_MIN = 13, OASIS_MAX = 19;
    private static final float OASIS_CHANCE = 0.4F;
    private static final long CAVE_TOP = MultiNoiseUtil.toLong(0.2F), CAVE_BOTTOM = MultiNoiseUtil.toLong(0.9F); // the depth range of lush and dripstone caves
    private static final int CREEK_MARGIN = 2; // the biome reaches this far past the water, so the cell holding a creek's edge is a creek cell
    private static volatile long seed;

    // One biome source's entries of our biomes (missing: not in its registry).
    public record Entries(Map<RegistryKey<Biome>, RegistryEntry<Biome>> biomes) {

        public static final Entries NONE = new Entries(Map.of());

        public Entries(RegistryEntryLookup<Biome> lookup) {
            this(entries(lookup));
        }

        private static Map<RegistryKey<Biome>, RegistryEntry<Biome>> entries(RegistryEntryLookup<Biome> lookup) {
            Map<RegistryKey<Biome>, RegistryEntry<Biome>> map = new HashMap<>();
            OURS.forEach(key -> lookup.getOptional(key).ifPresent(entry -> map.put(key, entry)));
            return Map.copyOf(map);
        }

        @Nullable
        RegistryEntry<Biome> get(RegistryKey<Biome> key) {
            return biomes.get(key);
        }

        public Stream<RegistryEntry<Biome>> stream() {
            return biomes.values().stream();
        }
    }

    private static RegistryKey<Biome> key(String name) {
        return RegistryKey.of(RegistryKeys.BIOME, Structuresexpanded.id(name));
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> seed = server.getSaveProperties().getGeneratorOptions().getSeed());
    }

    // Vanilla's biome for this spot (biome coordinates), or ours laid over it.
    public static RegistryEntry<Biome> replace(RegistryEntry<Biome> biome, int x, int y, int z, MultiNoiseUtil.MultiNoiseSampler noise, Entries ours) {
        if (ours == Entries.NONE || biome.matchesKey(BiomeKeys.LUSH_CAVES) || biome.matchesKey(BiomeKeys.DRIPSTONE_CAVES) || biome.matchesKey(BiomeKeys.DEEP_DARK)
                || !biome.isIn(BiomeTags.IS_OVERWORLD)) {
            return biome;
        }
        int blockX = (x << 2) + 2, blockZ = (z << 2) + 2; // the cell's middle
        RegistryEntry<Biome> surface = biome;
        Mountains.Mountain mountain = Mountains.at(seed, noise.temperature(), noise.humidity(), noise.continentalness(), blockX, blockZ);
        RegistryEntry<Biome> landform = mountain != null && mountain.covers(blockX, blockZ) ? ours.get(LANDFORMS.get(mountain.kind())) : null;
        if (landform != null) {
            surface = landform;
        } else if (biome.matchesKey(BiomeKeys.FOREST) || biome.matchesKey(BiomeKeys.TAIGA)) {
            boolean forest = biome.matchesKey(BiomeKeys.FOREST);
            RegistryEntry<Biome> dense = ours.get(forest ? DENSE_FOREST : DENSE_TAIGA);
            surface = dense != null && inBlob(seed ^ (forest ? FOREST_SALT : TAIGA_SALT), x << 2, z << 2, 448, 0.35F, 60, 130) ? dense : biome;
        }
        boolean desert = surface.matchesKey(BiomeKeys.DESERT), badlands = in(surface, BADLANDS);
        Blob oasisBlob = desert && ours.get(OASIS) != null ? oasis(blockX, blockZ) : null; // the cell's middle, as OasisFeature measures
        boolean oasis = oasisBlob != null && oasisBlob.ratio(blockX, blockZ) <= 1;
        boolean creek = in(surface, CREEK_HOSTS) && ours.get(CREEK) != null && Creeks.distance(seed, blockX, blockZ) < 2 + CREEK_MARGIN;
        boolean dry = (desert || badlands) && y >= 0 && ours.get(desert ? DESERT_CAVES : RED_DESERT_CAVES) != null
                && inBlob(seed ^ DESERT_CAVES_SALT ^ (desert ? 0 : 1), x << 2, z << 2, 288, 0.45F, 16, 32);
        boolean webbed = !dry && ours.get(WEBBED_CAVES) != null && inBlob(seed ^ CAVES_SALT, x << 2, z << 2, 320, 0.25F, 12, 24);
        if (!(oasis || creek || dry || webbed)) {
            return surface;
        }
        long depth = noise.sample(x, y, z).depth();
        if (depth < CAVE_TOP) {
            if (oasis) {
                return ours.get(OASIS);
            }
            if (creek) {
                double ground = Math.max(Creeks.ground(noise.depth(), blockX, blockZ), mountain == null ? 0 : mountain.height(blockX, blockZ));
                double width = Creeks.halfWidth(seed, blockX, blockZ, ground);
                return width >= 0.5 && Creeks.distance(seed, blockX, blockZ) < width + CREEK_MARGIN ? ours.get(CREEK) : surface;
            }
            return surface;
        }
        if (dry) {
            return ours.get(desert ? DESERT_CAVES : RED_DESERT_CAVES);
        }
        return webbed && depth <= CAVE_BOTTOM ? ours.get(WEBBED_CAVES) : surface;
    }

    public static boolean in(RegistryEntry<Biome> biome, Set<RegistryKey<Biome>> keys) {
        return biome.getKey().map(keys::contains).orElse(false);
    }

    // The oasis of this block column's grid cell, or null.
    @Nullable
    public static Blob oasis(int x, int z) {
        return blob(seed ^ OASIS_SALT, x, z, OASIS_CELL, OASIS_CHANCE, OASIS_MIN, OASIS_MAX);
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
