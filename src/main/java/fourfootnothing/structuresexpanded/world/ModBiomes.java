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

import java.util.Objects;
import java.util.stream.Stream;

// Our biomes (data/.../worldgen/biome; dense forest = forest with 48 tree tries a chunk, which is as many as find room: about 19 trunks against 11). Vanilla picks biomes from climate noise, where a small, rare biome can't be asked for, so
// they are laid over its pick instead (MultiNoiseBiomeSourceMixin): round blobs with a wavy rim on a grid seeded by the world, at most
// one per grid cell. Dense forest: blobs of radius 60-130 in about a third of the 448-block cells, only where vanilla has forest
// (about 5% of it). Webbed caves: blobs of radius 12-24 in a quarter of the 320-block cells, at the depths vanilla's cave biomes use,
// wherever there isn't one of those already. Montane jungle (jungle's JSON, mostly tall trees) and alpine taiga (taiga's): the footprints of our
// mountains (Mountains), top to bottom except for cave biomes. Red desert (desert's JSON, dead bushes and dead trees for plants): the part of a
// basin (Mountains) under sea level. Oasis (desert's JSON, the pool and its ground from OasisFeature): blobs of radius 13-19 in 0.4 of the 384-block
// cells, over desert only, at the surface. Moss caves (webbed caves' JSON without the cobwebs and spiders, covered by MossCaveFeature): like webbed caves
// but radius 14-28 in 0.35 of the 288-block cells, only under warm ground (jungle, savanna, desert, badlands) and above the deepslate (y 8 up).
public final class ModBiomes {

    public static final RegistryKey<Biome> DENSE_FOREST = RegistryKey.of(RegistryKeys.BIOME, Structuresexpanded.id("dense_forest"));
    public static final RegistryKey<Biome> WEBBED_CAVES = RegistryKey.of(RegistryKeys.BIOME, Structuresexpanded.id("webbed_caves"));
    public static final RegistryKey<Biome> MONTANE_JUNGLE = RegistryKey.of(RegistryKeys.BIOME, Structuresexpanded.id("montane_jungle"));
    public static final RegistryKey<Biome> ALPINE_TAIGA = RegistryKey.of(RegistryKeys.BIOME, Structuresexpanded.id("alpine_taiga"));
    public static final RegistryKey<Biome> RED_DESERT = RegistryKey.of(RegistryKeys.BIOME, Structuresexpanded.id("red_desert"));
    public static final RegistryKey<Biome> OASIS = RegistryKey.of(RegistryKeys.BIOME, Structuresexpanded.id("oasis"));
    public static final RegistryKey<Biome> MOSS_CAVES = RegistryKey.of(RegistryKeys.BIOME, Structuresexpanded.id("moss_caves"));
    private static final long FOREST_SALT = 0x5DE7F0E5L, CAVES_SALT = 0x3EBBEDCAL, OASIS_SALT = 0x0A515L, MOSS_SALT = 0x6055CA7EL;
    private static final int OASIS_CELL = 384, OASIS_MIN = 13, OASIS_MAX = 19;
    private static final float OASIS_CHANCE = 0.4F;
    private static final long WARM = MultiNoiseUtil.toLong(0.2F); // vanilla's jungle / savanna / desert / badlands temperatures
    private static final int MOSS_BOTTOM = 2; // biome y: block y 8, over the deepslate
    private static final long CAVE_TOP = MultiNoiseUtil.toLong(0.2F), CAVE_BOTTOM = MultiNoiseUtil.toLong(0.9F); // the depth range of lush and dripstone caves
    private static volatile long seed;

    // One biome source's entries of our biomes (null: not in its registry).
    public record Entries(RegistryEntry<Biome> dense, RegistryEntry<Biome> webbed, RegistryEntry<Biome> montane, RegistryEntry<Biome> alpine, RegistryEntry<Biome> red,
                          RegistryEntry<Biome> oasis, RegistryEntry<Biome> moss) {

        public static final Entries NONE = new Entries(null, null, null, null, null, null, null);

        public Entries(RegistryEntryLookup<Biome> biomes) {
            this(biomes.getOptional(DENSE_FOREST).orElse(null), biomes.getOptional(WEBBED_CAVES).orElse(null),
                    biomes.getOptional(MONTANE_JUNGLE).orElse(null), biomes.getOptional(ALPINE_TAIGA).orElse(null), biomes.getOptional(RED_DESERT).orElse(null),
                    biomes.getOptional(OASIS).orElse(null), biomes.getOptional(MOSS_CAVES).orElse(null));
        }

        public Stream<RegistryEntry<Biome>> stream() {
            return Stream.of(dense, webbed, montane, alpine, red, oasis, moss).filter(Objects::nonNull);
        }
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> seed = server.getSaveProperties().getGeneratorOptions().getSeed());
    }

    // Vanilla's biome for this spot (biome coordinates), or ours laid over it.
    public static RegistryEntry<Biome> replace(RegistryEntry<Biome> biome, int x, int y, int z, MultiNoiseUtil.MultiNoiseSampler noise, Entries ours) {
        if (ours == Entries.NONE) {
            return biome;
        }
        boolean cave = biome.matchesKey(BiomeKeys.LUSH_CAVES) || biome.matchesKey(BiomeKeys.DRIPSTONE_CAVES) || biome.matchesKey(BiomeKeys.DEEP_DARK);
        if (!cave && ours.montane != null && ours.alpine != null && ours.red != null && biome.isIn(BiomeTags.IS_OVERWORLD)) {
            Mountains.Mountain mountain = Mountains.at(seed, noise.temperature(), noise.humidity(), noise.continentalness(), (x << 2) + 2, (z << 2) + 2);
            if (mountain != null && mountain.covers((x << 2) + 2, (z << 2) + 2)) {
                return switch (mountain.kind()) {
                    case MONTANE_JUNGLE -> ours.montane;
                    case ALPINE_TAIGA -> ours.alpine;
                    case RED_DESERT -> ours.red;
                };
            }
        }
        if (biome.matchesKey(BiomeKeys.FOREST)) {
            return ours.dense != null && inBlob(seed ^ FOREST_SALT, x << 2, z << 2, 448, 0.35F, 60, 130) ? ours.dense : biome;
        }
        Blob blob = biome.matchesKey(BiomeKeys.DESERT) && ours.oasis != null ? oasis((x << 2) + 2, (z << 2) + 2) : null; // the cell's middle, as OasisFeature measures
        boolean oasis = blob != null && blob.ratio((x << 2) + 2, (z << 2) + 2) <= 1;
        boolean webbed = ours.webbed != null && inBlob(seed ^ CAVES_SALT, x << 2, z << 2, 320, 0.25F, 12, 24);
        boolean mossy = ours.moss != null && y >= MOSS_BOTTOM && inBlob(seed ^ MOSS_SALT, x << 2, z << 2, 288, 0.35F, 14, 28);
        if (cave || !(oasis || webbed || mossy) || !biome.isIn(BiomeTags.IS_OVERWORLD)) {
            return biome;
        }
        MultiNoiseUtil.NoiseValuePoint point = noise.sample(x, y, z);
        if (point.depth() < CAVE_TOP) {
            return oasis ? ours.oasis : biome;
        }
        return point.depth() > CAVE_BOTTOM ? biome : mossy && point.temperatureNoise() >= WARM ? ours.moss : webbed ? ours.webbed : biome;
    }

    // The oasis of this block column's grid cell, or null.
    @Nullable
    public static Blob oasis(int x, int z) {
        return blob(seed ^ OASIS_SALT, x, z, OASIS_CELL, OASIS_CHANCE, OASIS_MIN, OASIS_MAX);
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
