package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.gen.densityfunction.DensityFunction;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

// The landforms of the montane jungle, alpine taiga, stone flats and coloured badlands biomes: at most one per 1536-block grid cell
// (nine in ten cells try), picked by the climate at its middle, which must be inland. Jungle-warm and humid: a long uneven climb to a
// rolling top at y 240-265. Cold and humid: a massif with broad peaks and crests like vanilla's jagged peaks, up to y 290 or so.
// Temperate or dry cold (windswept hills' climate): stone flats, an upland as flat as plains at y 100-124 (land over it inside the rim is
// shaved down to it, MountainDensity), placed so its rim meets vanilla's
// windswept hills where the cell has them (always made then, else in 30% of those cells). Desert-hot, 60%: coloured badlands, smooth mounds
// up to y 125-160 over a rolling valley floor at y 70.
// MountainDensity shapes the terrain to height(), ModBiomes lays the biome over the same footprint.
public final class Mountains {

    public static final int FLOOR = 56;    // a mountain leaves the terrain under this alone (caves stay)
    public static final int MAX_TOP = 305; // room for trees under the build limit
    public static final int BIOME_HEIGHT = 90; // a mountain's biome covers the columns it reaches this high in
    public static final int FLATS_LOWEST = 97; // under the lowest stone flats top: nothing to shave
    private static final int CELL = 1536, MARGIN = 600, FOOT = 40, SHOULDER = 44;
    private static final float CHANCE = 0.9F, FLATS_CHANCE = 0.3F, BADLANDS_CHANCE = 0.6F;
    private static final double WINDSWEPT_EROSION = 0.5, WINDSWEPT_BAND = 0.05; // vanilla's windswept hills' erosion band: 0.45-0.55
    private static final int FLATS_TRIES = 16, CACHE_SIZE = 4096;
    private static final Map<Long, Optional<Mountain>> CELLS = new ConcurrentHashMap<>(); // created once a cell: the flats' search is slow
    private static final long SALT = 0x4D4F554E54L;
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(SALT));
    private static final ThreadLocal<Last> LAST = ThreadLocal.withInitial(Last::new);

    public enum Kind { MONTANE_JUNGLE, ALPINE_TAIGA, STONE_FLATS, COLOURED_BADLANDS }

    // The last cell this thread asked about, and the heights of its last 256 columns (chunks are sampled block by block).
    private static final class Last {
        Object climate;
        long seed, cell;
        Mountain mountain;
        final long[] columns = new long[256];
        final double[] heights = new double[256];
    }

    // top: a mountain's highest ground.
    public record Mountain(Kind kind, int x, int z, int radius, int top, double shift) {

        // How high the ground is to be in this block column, 0 outside.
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

        // This column takes the landform's biome: the badlands' whole footprint (valleys too), the others where they rise past y 90.
        public boolean covers(int blockX, int blockZ) {
            return kind == Kind.COLOURED_BADLANDS ? outline(blockX, blockZ) < 1 : height(blockX, blockZ) >= BIOME_HEIGHT;
        }

        // How much land standing over the stone flats' top is shaved down to it: all of it in the middle half, none from 3/4 out.
        public double shave(int blockX, int blockZ) {
            return kind == Kind.STONE_FLATS ? smooth((0.75 - outline(blockX, blockZ)) / 0.25) : 0;
        }

        // Distance from the middle over the radius, with a wandering rim: under 1 inside. The stone flats and badlands wander further and
        // slower, so they don't read as circles.
        private double outline(int blockX, int blockZ) {
            double dx = blockX - x, dz = blockZ - z, distance = Math.sqrt(dx * dx + dz * dz) / radius;
            boolean wide = kind == Kind.STONE_FLATS || kind == Kind.COLOURED_BADLANDS;
            return distance > 1.35 ? distance : distance + (wide ? 0.32 * noise(blockX, blockZ, 260, 6) : 0.13 * noise(blockX, blockZ, 150, 0));
        }

        private double compute(int blockX, int blockZ) {
            double d = outline(blockX, blockZ);
            if (d >= 1) {
                return 0;
            }
            if (kind == Kind.STONE_FLATS) {
                // the outer 55% climbs to a top as flat as plains (a block or two of rise and fall)
                double edge = smooth((1 - d) / 0.55);
                return FOOT + (top - FOOT) * edge + (1.5 * noise(blockX, blockZ, 90, 2) + 0.5 * noise(blockX, blockZ, 25, 3)) * edge;
            }
            if (kind == Kind.COLOURED_BADLANDS) {
                // smooth mounds like vanilla's badlands hills where the field noise passes a threshold that rises towards the rim, each
                // mound's height from slow noise; between them a rolling valley floor at about y 70 that sinks away over the outer 15%
                double edge = smooth((1 - d) / 0.35), floor = 50 + 20 * smooth((1 - d) / 0.15) + 4 * noise(blockX, blockZ, 80, 4) + 1.5 * noise(blockX, blockZ, 25, 6);
                double field = noise(blockX, blockZ, 140, 1) + 0.35 * noise(blockX, blockZ, 55, 2) + 0.1 * noise(blockX, blockZ, 22, 5);
                double rise = smooth((field + 0.3 - 0.8 * (1 - edge)) / 0.9); // sides about 80 blocks wide
                double mound = MathHelper.lerp(0.5 + 0.5 * noise(blockX, blockZ, 300, 3), top - 35, top) - 70;
                return floor + rise * mound + 2 * noise(blockX, blockZ, 30, 7) * rise;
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

        private static double smooth(double t) {
            t = MathHelper.clamp(t, 0, 1);
            return t * t * (3 - 2 * t);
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
    public static Mountain at(long seed, DensityFunction temperature, DensityFunction humidity, DensityFunction continents, DensityFunction erosion,
                              int blockX, int blockZ) {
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
            long key = seed * 31 + cell;
            Optional<Mountain> mountain = CELLS.get(key);
            if (mountain == null) {
                if (CELLS.size() > CACHE_SIZE) {
                    CELLS.clear(); // shortcut: dropped wholesale, the cells in use get made again
                }
                mountain = Optional.ofNullable(create(hash, cellX, cellZ, temperature, humidity, continents, erosion));
                CELLS.put(key, mountain);
            }
            last.mountain = mountain.orElse(null);
            Arrays.fill(last.columns, ChunkPos.MARKER);
        }
        return last.mountain;
    }

    private static Mountain create(long hash, int cellX, int cellZ, DensityFunction temperature, DensityFunction humidity, DensityFunction continents,
                                   DensityFunction erosion) {
        Random random = Random.create(hash);
        int room = CELL - 2 * MARGIN, x = cellX * CELL + MARGIN + random.nextInt(room), z = cellZ * CELL + MARGIN + random.nextInt(room);
        Kind kind = kind(x, z, temperature, humidity, continents);
        if (kind == null) {
            return null;
        }
        int radius = random.nextInt(81), top = random.nextInt(13); // the jungle's and alpine's draws first, as before the other kinds
        double shift = random.nextDouble() * 1000;
        return switch (kind) {
            case MONTANE_JUNGLE -> new Mountain(kind, x, z, 400 + radius, 240 + top * 2, shift);
            case ALPINE_TAIGA -> new Mountain(kind, x, z, 340 + radius * 4 / 3, 295 + top, shift);
            case STONE_FLATS -> {
                // of a few spots of the cell with the flats' climate, the one whose rim comes closest to vanilla's windswept hills (gravelly
                // hills too); a cell where the rim meets them always has flats, the others 30% of the time
                int size = 300 + radius * 4 / 3;
                double best = windswept(x, z, size, erosion);
                for (int i = 0; i < FLATS_TRIES; i++) {
                    int tryX = cellX * CELL + MARGIN + random.nextInt(room), tryZ = cellZ * CELL + MARGIN + random.nextInt(room);
                    double off = windswept(tryX, tryZ, size, erosion);
                    if (off < best && kind(tryX, tryZ, temperature, humidity, continents) == Kind.STONE_FLATS) {
                        best = off;
                        x = tryX;
                        z = tryZ;
                    }
                }
                yield best <= WINDSWEPT_BAND || random.nextFloat() < FLATS_CHANCE ? new Mountain(kind, x, z, size, 100 + top * 2, shift) : null;
            }
            case COLOURED_BADLANDS -> random.nextFloat() < BADLANDS_CHANCE ? new Mountain(kind, x, z, 260 + radius * 4 / 3, 125 + top * 3, shift) : null;
        };
    }

    // How far from windswept hills' erosion the land just past a rim of this size gets at its nearest (of 12 points round it).
    private static double windswept(int x, int z, int radius, DensityFunction erosion) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            int px = x + (int) (Math.cos(angle) * radius * 1.1), pz = z + (int) (Math.sin(angle) * radius * 1.1);
            best = Math.min(best, Math.abs(erosion.sample(new DensityFunction.UnblendedNoisePos(px, 0, pz)) - WINDSWEPT_EROSION));
        }
        return best;
    }

    // The landform a cell centred here would have by its climate (null: none, or not inland).
    private static Kind kind(int x, int z, DensityFunction temperature, DensityFunction humidity, DensityFunction continents) {
        DensityFunction.NoisePos middle = new DensityFunction.UnblendedNoisePos(x, 0, z);
        if (continents.sample(middle) < -0.11) {
            return null;
        }
        double warmth = temperature.sample(middle); // vanilla's bands: over 0.55 desert, 0.2-0.55 jungle, under -0.15 taiga and snow
        boolean humid = humidity.sample(middle) >= -0.1;
        return warmth > 0.55 ? Kind.COLOURED_BADLANDS : warmth >= 0.2 ? (humid ? Kind.MONTANE_JUNGLE : null)
                : humid && warmth < -0.15 ? Kind.ALPINE_TAIGA : Kind.STONE_FLATS;
    }
}
