package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.gen.densityfunction.DensityFunction;

import java.util.Arrays;

// The giant mountains of the montane jungle and alpine taiga biomes: at most one per 1024-block grid cell (half the cells try), where the
// climate at its middle is inland and jungle-warm (a steep-sided table mountain, top at y 240-265) or cold (jagged ridges up to y 305),
// both humid enough for trees. MountainDensity raises the terrain to height(), ModBiomes lays the biome over the same footprint.
public final class Mountains {

    public static final int FLOOR = 56;    // terrain under this is left alone (caves stay)
    public static final int MAX_TOP = 305; // room for trees under the build limit
    public static final int BIOME_HEIGHT = 90; // the biome covers the columns the mountain reaches this high in
    private static final int CELL = 1024, MARGIN = 340, FOOT = 40, BENCH = 16;
    private static final float CHANCE = 0.5F;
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
            double d = distance + 0.13 * noise(blockX, blockZ, 120, 0); // a wandering outline
            if (d >= 1) {
                return 0;
            }
            if (jungle) { // cliffs over the outer 30%, a rolling table top inside
                double cliff = Math.min(1, (1 - d) / 0.3), rise = cliff * cliff * (3 - 2 * cliff);
                return FOOT + (top - FOOT + 7 * noise(blockX, blockZ, 70, 1) + 3 * noise(blockX, blockZ, 23, 2)) * rise
                        + 56 * noise(blockX, blockZ, 28, 3) * rise * (1 - rise);
            }
            double ridge = 1 - Math.abs(noise(blockX, blockZ, 100, 1)), crag = 1 - Math.abs(noise(blockX, blockZ, 36, 2)); // sharp crests
            double height = FOOT + (top - FOOT) * (1 - d) * (0.5 + 0.36 * ridge * ridge + 0.14 * crag) + 4 * noise(blockX, blockZ, 10, 3) * (1 - d);
            // benches for trees: each 16 blocks of height go flatter, then steeper. Meadows (about a third of it): wide level benches, room for a tent
            double meadow = MathHelper.clamp(noise(blockX, blockZ, 150, 4) * 3 - 0.3, 0, 1), level = 0.5 + 0.3 * meadow;
            double step = height / BENCH, part = step - Math.floor(step);
            return Math.min(MAX_TOP, MathHelper.lerp(0.75 + 0.25 * meadow, height, BENCH * (Math.floor(step) + MathHelper.clamp((part - level / 2) / (1 - level), 0, 1))));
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
        return jungle ? new Mountain(true, x, z, 150 + random.nextInt(61), 240 + random.nextInt(26), random.nextDouble() * 1000)
                : new Mountain(false, x, z, 200 + random.nextInt(71), 300 + random.nextInt(41), random.nextDouble() * 1000);
    }
}
