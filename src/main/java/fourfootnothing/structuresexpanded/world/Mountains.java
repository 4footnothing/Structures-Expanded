package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.gen.densityfunction.DensityFunction;

import java.util.Arrays;

// The landforms of the montane jungle, alpine taiga and red desert biomes: at most one per 1536-block grid cell (nine in ten cells try),
// picked by the climate at its middle, which must be inland. Jungle-warm and humid: a long uneven climb to a rolling top at y 240-265.
// Cold and humid: a massif with broad peaks and crests like vanilla's jagged peaks, up to y 290 or so. Desert-hot: a basin sunk to y 34-46.
// MountainDensity shapes the terrain to height(), ModBiomes lays the biome over the same footprint.
public final class Mountains {

    public static final int FLOOR = 56;    // a mountain leaves the terrain under this alone (caves stay)
    public static final int MAX_TOP = 305; // room for trees under the build limit
    public static final int BIOME_HEIGHT = 90; // a mountain's biome covers the columns it reaches this high in
    public static final int SEA = 63;      // a basin's biome (and dry air) covers the columns it sinks under this in
    public static final int BASIN_MIN = 30, BASIN_RIM = 100; // the heights a basin's floor lies between
    private static final int CELL = 1536, MARGIN = 600, FOOT = 40, SHOULDER = 44;
    private static final float CHANCE = 0.9F;
    private static final long SALT = 0x4D4F554E54L;
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(SALT));
    private static final ThreadLocal<Last> LAST = ThreadLocal.withInitial(Last::new);

    public enum Kind { MONTANE_JUNGLE, ALPINE_TAIGA, RED_DESERT }

    // The last cell this thread asked about, and the heights of its last 256 columns (chunks are sampled block by block).
    private static final class Last {
        Object climate;
        long seed, cell;
        Mountain mountain;
        final long[] columns = new long[256];
        final double[] heights = new double[256];
    }

    // top: a mountain's highest ground, a basin's lowest.
    public record Mountain(Kind kind, int x, int z, int radius, int top, double shift) {

        public boolean basin() {
            return kind == Kind.RED_DESERT;
        }

        // How high the ground is to be in this block column (a mountain raises it to that, a basin cuts it down to that), 0 outside.
        public double height(int blockX, int blockZ) {
            Last last = LAST.get();
            if (last.mountain != this) {
                return compute(blockX, blockZ);
            }
            int slot = (blockX & 15) << 4 | blockZ & 15;
            long column = ChunkPos.toLong(blockX, blockZ);
            if (last.columns[slot] != column) {
                last.columns[slot] = column;
                last.heights[slot] = compute(blockX, blockZ);
            }
            return last.heights[slot];
        }

        // This column takes the landform's biome.
        public boolean covers(int blockX, int blockZ) {
            double height = height(blockX, blockZ);
            return basin() ? height != 0 && height < SEA : height >= BIOME_HEIGHT;
        }

        private double compute(int blockX, int blockZ) {
            double dx = blockX - x, dz = blockZ - z, distance = Math.sqrt(dx * dx + dz * dz) / radius;
            if (distance > 1.25) {
                return 0;
            }
            double d = distance + 0.13 * noise(blockX, blockZ, 150, 0); // a wandering outline
            if (d >= 1) {
                return 0;
            }
            if (kind == Kind.RED_DESERT) { // slopes over the outer half, a floor of low dunes inside
                double bowl = Math.min(1, (1 - d) / 0.5), sunk = bowl * bowl * (3 - 2 * bowl);
                double floor = MathHelper.lerp(sunk, BASIN_RIM, top) + (3 * noise(blockX, blockZ, 34, 1) + 1.5 * noise(blockX, blockZ, 12, 2)) * sunk;
                return floor >= BASIN_RIM - 1 ? 0 : floor;
            }
            if (kind == Kind.MONTANE_JUNGLE) {
                // the climb takes the outer 75%, running ahead and falling behind (spurs and valleys); the inner 25% is the rolling top
                double climb = MathHelper.clamp((1 - d) / 0.75 + (0.14 * noise(blockX, blockZ, 130, 1) + 0.04 * noise(blockX, blockZ, 45, 2)) * Math.min(1, (1 - d) * 5), 0, 1);
                double height = FOOT + (top - FOOT) * MathHelper.lerp(0.5, climb, climb * climb * (3 - 2 * climb)) + (7 * noise(blockX, blockZ, 70, 3) + 3 * noise(blockX, blockZ, 23, 4)) * climb;
                double step = height / SHOULDER, part = step - Math.floor(step); // shoulders: every 44 blocks of height a gentler stretch, then a steeper one
                return MathHelper.lerp(0.35, height, SHOULDER * (Math.floor(step) + MathHelper.clamp(part * 2 - 0.5, 0, 1)));
            }
            // a massif that steepens towards the middle, long crests, and broad peaks that grow with the height (about 1.8 blocks a step up high, at most 6)
            double slope = 1 - d, ridge = 1 - Math.abs(noise(blockX, blockZ, 130, 1)), crest = 1 - Math.abs(noise(blockX, blockZ, 80, 2));
            double peak = Math.max(0, noise(blockX, blockZ, 60, 3)), high = slope * Math.sqrt(slope);
            return Math.min(MAX_TOP, FOOT + (top - FOOT) * (Math.pow(slope, 1.3) * (0.64 + 0.16 * ridge * ridge) + high * (0.2 * peak + 0.1 * crest * crest))
                    + 1.5 * noise(blockX, blockZ, 13, 4) * slope);
        }

        private double noise(int blockX, int blockZ, double scale, int layer) {
            return NOISE.sample(blockX / scale + shift + layer * 57.3, blockZ / scale - shift);
        }

        // A cave runs through this block of the mountain: winding tunnels (they may open onto the slopes) and, 10 blocks or more in, big chambers.
        public boolean cave(int blockX, int y, int blockZ, double height) {
            double tunnel = NOISE.sample(blockX / 80.0 + shift, y / 50.0, blockZ / 80.0 - shift);
            if (Math.abs(tunnel) < 0.07 && Math.abs(NOISE.sample(blockX / 80.0 - shift, y / 50.0 + 31.7, blockZ / 80.0 + shift)) < 0.07) {
                return true;
            }
            return height - y >= 10 && NOISE.sample(blockX / 60.0 + shift, y / 34.0 - 77.1, blockZ / 60.0 + shift) > 0.6;
        }
    }

    // The landform of this block column's grid cell, or null. The climate functions are the world's (any wrapping of them gives the same answer).
    public static Mountain at(long seed, DensityFunction temperature, DensityFunction humidity, DensityFunction continents, int blockX, int blockZ) {
        int cellX = Math.floorDiv(blockX, CELL), cellZ = Math.floorDiv(blockZ, CELL);
        long hash = seed ^ SALT ^ cellX * 341873128712L ^ cellZ * 132897987541L; // then splitmix64's finish
        hash = (hash ^ hash >>> 30) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ hash >>> 27) * 0x94D049BB133111EBL;
        hash ^= hash >>> 31;
        if ((hash & 0xFFFF) >= CHANCE * 0x10000) {
            return null;
        }
        Last last = LAST.get();
        long cell = ChunkPos.toLong(cellX, cellZ);
        if (last.climate != temperature || last.seed != seed || last.cell != cell) {
            last.climate = temperature;
            last.seed = seed;
            last.cell = cell;
            last.mountain = create(hash, cellX, cellZ, temperature, humidity, continents);
            Arrays.fill(last.columns, ChunkPos.MARKER);
        }
        return last.mountain;
    }

    private static Mountain create(long hash, int cellX, int cellZ, DensityFunction temperature, DensityFunction humidity, DensityFunction continents) {
        Random random = Random.create(hash);
        int room = CELL - 2 * MARGIN, x = cellX * CELL + MARGIN + random.nextInt(room), z = cellZ * CELL + MARGIN + random.nextInt(room);
        DensityFunction.NoisePos middle = new DensityFunction.UnblendedNoisePos(x, 0, z);
        double warmth = temperature.sample(middle); // vanilla's bands: over 0.55 desert, 0.2-0.55 jungle, under -0.15 taiga and snow
        Kind kind = warmth > 0.55 ? Kind.RED_DESERT : warmth >= 0.2 ? Kind.MONTANE_JUNGLE : warmth < -0.15 ? Kind.ALPINE_TAIGA : null;
        double inland = continents.sample(middle); // a basin keeps further from the sea, which would run into it
        if (kind == null || inland < (kind == Kind.RED_DESERT ? 0.1 : -0.11) || kind != Kind.RED_DESERT && humidity.sample(middle) < -0.1) {
            return null;
        }
        int radius = random.nextInt(81), top = random.nextInt(13);
        double shift = random.nextDouble() * 1000;
        return switch (kind) {
            case MONTANE_JUNGLE -> new Mountain(kind, x, z, 400 + radius, 240 + top * 2, shift);
            case ALPINE_TAIGA -> new Mountain(kind, x, z, 340 + radius * 4 / 3, 295 + top, shift);
            case RED_DESERT -> new Mountain(kind, x, z, 170 + radius, 34 + top, shift);
        };
    }
}
