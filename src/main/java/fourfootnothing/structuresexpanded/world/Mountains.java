package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.gen.densityfunction.DensityFunction;

import java.util.Arrays;

// The giant mountains of the montane jungle and alpine taiga biomes: at most one per 1536-block grid cell (nine in ten cells try), where
// the climate at its middle is inland and jungle-warm (a long uneven climb to a rolling top at y 240-265) or cold (a massif with
// spikes and crests like vanilla's jagged peaks, up to y 305), both humid enough for trees. MountainDensity raises the terrain to
// height(), ModBiomes lays the biome over the same footprint.
public final class Mountains {

    public static final int FLOOR = 56;    // terrain under this is left alone (caves stay)
    public static final int MAX_TOP = 305; // room for trees under the build limit
    public static final int BIOME_HEIGHT = 90; // the biome covers the columns the mountain reaches this high in
    private static final int CELL = 1536, MARGIN = 600, FOOT = 40, SHOULDER = 44;
    private static final float CHANCE = 0.9F;
    private static final long SALT = 0x4D4F554E54L;
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(SALT));
    private static final ThreadLocal<Last> LAST = ThreadLocal.withInitial(Last::new);

    // The last cell this thread asked about, and the heights of its last 256 columns (chunks are sampled block by block).
    private static final class Last {
        Object climate;
        long seed, cell;
        Mountain mountain;
        final long[] columns = new long[256];
        final double[] heights = new double[256];
    }

    public record Mountain(boolean jungle, int x, int z, int radius, int top, double shift) {

        // How high the mountain's ground is in this block column, 0 outside it.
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

        private double compute(int blockX, int blockZ) {
            double dx = blockX - x, dz = blockZ - z, distance = Math.sqrt(dx * dx + dz * dz) / radius;
            if (distance > 1.25) {
                return 0;
            }
            double d = distance + 0.13 * noise(blockX, blockZ, 150, 0); // a wandering outline
            if (d >= 1) {
                return 0;
            }
            if (jungle) {
                // the climb takes the outer 75%, running ahead and falling behind (spurs and valleys); the inner 25% is the rolling top
                double climb = MathHelper.clamp((1 - d) / 0.75 + (0.14 * noise(blockX, blockZ, 130, 1) + 0.04 * noise(blockX, blockZ, 45, 2)) * Math.min(1, (1 - d) * 5), 0, 1);
                double height = FOOT + (top - FOOT) * MathHelper.lerp(0.5, climb, climb * climb * (3 - 2 * climb)) + (7 * noise(blockX, blockZ, 70, 3) + 3 * noise(blockX, blockZ, 23, 4)) * climb;
                double step = height / SHOULDER, part = step - Math.floor(step); // shoulders: every 44 blocks of height a gentler stretch, then a steeper one
                return MathHelper.lerp(0.35, height, SHOULDER * (Math.floor(step) + MathHelper.clamp(part * 2 - 0.5, 0, 1)));
            }
            // a massif that steepens towards the middle, long crests, and spikes that grow with the height
            double slope = 1 - d, ridge = 1 - Math.abs(noise(blockX, blockZ, 130, 1)), crest = 1 - Math.abs(noise(blockX, blockZ, 48, 2));
            double spike = Math.max(0, noise(blockX, blockZ, 22, 3)), high = slope * Math.sqrt(slope);
            return Math.min(MAX_TOP, FOOT + (top - FOOT) * (Math.pow(slope, 1.3) * (0.64 + 0.16 * ridge * ridge) + high * (0.2 * spike * Math.sqrt(spike) + 0.1 * crest * crest))
                    + 3 * noise(blockX, blockZ, 9, 4) * slope);
        }

        private double noise(int blockX, int blockZ, double scale, int layer) {
            return NOISE.sample(blockX / scale + shift + layer * 57.3, blockZ / scale - shift);
        }
    }

    // The mountain of this block column's grid cell, or null. The climate functions are the world's (any wrapping of them gives the same answer).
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

    public static double height(long seed, DensityFunction temperature, DensityFunction humidity, DensityFunction continents, int blockX, int blockZ) {
        Mountain mountain = at(seed, temperature, humidity, continents, blockX, blockZ);
        return mountain == null ? 0 : mountain.height(blockX, blockZ);
    }

    private static Mountain create(long hash, int cellX, int cellZ, DensityFunction temperature, DensityFunction humidity, DensityFunction continents) {
        Random random = Random.create(hash);
        int room = CELL - 2 * MARGIN, x = cellX * CELL + MARGIN + random.nextInt(room), z = cellZ * CELL + MARGIN + random.nextInt(room);
        DensityFunction.NoisePos middle = new DensityFunction.UnblendedNoisePos(x, 0, z);
        double warmth = temperature.sample(middle);
        boolean jungle = warmth >= 0.2 && warmth <= 0.55; // vanilla's jungle band; under -0.15 is its taiga and snow
        if (!jungle && warmth >= -0.15 || humidity.sample(middle) < -0.1 || continents.sample(middle) < -0.11) {
            return null;
        }
        return jungle ? new Mountain(true, x, z, 400 + random.nextInt(81), 240 + random.nextInt(26), random.nextDouble() * 1000)
                : new Mountain(false, x, z, 340 + random.nextInt(111), 295 + random.nextInt(16), random.nextDouble() * 1000);
    }
}
