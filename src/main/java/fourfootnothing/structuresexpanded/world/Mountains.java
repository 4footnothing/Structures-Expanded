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

// The landforms of the montane jungle, alpine taiga, stony flats and coloured badlands biomes: at most one per 1536-block grid cell
// (nine in ten cells try, the montane jungle 99 in 100), picked by the climate at its middle, which must be inland. Jungle-warm and humid: a long uneven climb to a
// rolling top at y 240-265, standing on foothills that rise from the land round it over 320 blocks to 55% of its top (jungle biome,
// ModBiomes). Cold and humid: a massif with broad peaks and crests like vanilla's jagged peaks, up to y 290 or so (snowy in vanilla's
// coldest band).
// Temperate or dry cold (windswept hills' climate): stony flats, land rolling like plains round y 66-70: vanilla's land blended towards it, all
// of it inside 55% of the radius, less and less out to the rim (MountainDensity), so the land round them runs smoothly into them; placed so its
// rim meets vanilla's windswept hills where the cell has them (always made then, else in 30% of those cells). Desert-hot, 60%: coloured badlands, smooth mounds up to y 125-160 over a rolling valley floor at y 70.
// The mountains and flats give way where vanilla has rivers and the sea (open()): a mountain (and the montane's foothills) sinks into valleys
// along vanilla's rivers, 160-block sides, the flats' rim draws back from them; a mountain takes the spot of its cell with the least river
// and sea under it, and isn't made if even that has a valley through its middle (it would stand in pieces).
// A landform may reach past its cell (the montane's foothills): at() also asks the neighbouring cells near an edge and takes the highest.
// MountainDensity shapes the terrain to height(), ModBiomes lays the biome over the same footprint.
public final class Mountains {

    public static final int FLOOR = 56;    // a mountain leaves the terrain under this alone (caves stay)
    public static final int MAX_TOP = 305; // room for trees under the build limit
    public static final int BIOME_HEIGHT = 90; // a mountain's biome covers the columns it reaches this high in
    public static final int FLATS_FLOOR = 20; // under this the stony flats leave vanilla's terrain alone (their ground, less the estimate's drop and the cave fade)
    private static final int CELL = 1536, MARGIN = 600, FOOT = 40, SHOULDER = 44, GRID = 8;
    private static final int VALLEY = 160, BANK = 48, BANK_FLOOR = 12, MOUNTAIN_TRIES = 16; // ramps: a mountain's valley sides, the flats' banks
    private static final double RIVER = 0.06, SEA = -0.15;
    private static final double MIDDLE_OPEN = 0.3; // a mountain whose middle is this open or more isn't made
    private static final double OPEN = 1.1; // how far a river or the sea pushes the flats' rim in (1: to the middle)
    private static final double FLATS_BIOME = 0.8;
    private static final double FLATS_BLEND = 0.45; // the stony flats blend vanilla's land into theirs over this outer share of the radius
    private static final int APRON = 320; // the montane's foothills, blocks past its rim
    private static final double APRON_SHARE = 0.55; // their height at the rim, of the montane's top
    private static final int EDGE = 280; // a landform reaches at most this far into a neighbouring cell (montane: 1.13 * 480 + 320 - MARGIN)
    private static final float CHANCE = 0.9F, MONTANE_CHANCE = 0.99F, FLATS_CHANCE = 0.3F, BADLANDS_CHANCE = 0.6F;
    private static final float FLATS_KEEP = 0.85F; // of the stony flats that would be made, this share is (15% fewer, Dec 5)
    private static final double WINDSWEPT_EROSION = 0.5, WINDSWEPT_BAND = 0.05; // vanilla's windswept hills' erosion band: 0.45-0.55
    private static final int FLATS_TRIES = 16, CACHE_SIZE = 4096;
    private static final int MISFIT = 40; // blocks off the flats' top vanilla's land may lie...
    private static final double MISFIT_SHARE = 0.2; // ...over at most this share of their footprint (bad ones measured 0.37-0.45, the rest under 0.16)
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
        final Mountain[] neighbours = new Mountain[9];
        final boolean[] known = new boolean[9];
        final long[] columns = new long[256], flatColumns = new long[256];
        final double[] heights = new double[256], flatness = new double[256];
        final Mountain[] owners = new Mountain[256]; // a neighbouring cell's landform reaching in (the montane's foothills): its heights
        final long[] otherColumns = new long[256];
        final double[] otherHeights = new double[256];
    }

    // top: a mountain's highest ground.
    // open: how open the footprint is every 8 blocks, 0-1 (open(): rivers and sea; null: never opens).
    public record Mountain(Kind kind, int x, int z, int radius, int top, double shift, float[] open) {

        // How high the ground is to be in this block column, 0 outside.
        public double height(int blockX, int blockZ) {
            Last last = LAST.get();
            int slot = (blockX & 15) << 4 | blockZ & 15;
            long column = ChunkPos.toLong(blockX, blockZ);
            if (last.mountain != this) { // a neighbour's: asked for every block where its foothills reach in, so kept too
                if (last.owners[slot] != this || last.otherColumns[slot] != column) {
                    last.owners[slot] = this;
                    last.otherColumns[slot] = column;
                    last.otherHeights[slot] = compute(blockX, blockZ);
                }
                return last.otherHeights[slot];
            }
            if (last.columns[slot] != column) {
                last.columns[slot] = column;
                last.heights[slot] = compute(blockX, blockZ);
            }
            return last.heights[slot];
        }

        // This column takes the landform's biome: the badlands' whole footprint (valleys too), the flats inside 0.8 of their rim, the others where
        // they rise past y 90.
        public boolean covers(int blockX, int blockZ) {
            return kind == Kind.COLOURED_BADLANDS ? outline(blockX, blockZ) < 1 : kind == Kind.STONE_FLATS ? outline(blockX, blockZ) < FLATS_BIOME
                    : (kind != Kind.MONTANE_JUNGLE || outline(blockX, blockZ) < 1) && height(blockX, blockZ) >= BIOME_HEIGHT;
        }

        // The montane's foothills (past its rim), jungle biome.
        public boolean foothills(int blockX, int blockZ) {
            if (kind != Kind.MONTANE_JUNGLE) {
                return false;
            }
            double d = outline(blockX, blockZ);
            return d >= 1 && d < 1 + (double) APRON / radius;
        }

        // How far from the middle this landform can raise the ground, in blocks.
        public double reach() {
            return Mountains.reach(kind, radius);
        }

        // Distance from the middle over the radius (rim: 1), for StoneFlatsFeature's grass.
        public double rim(int blockX, int blockZ) {
            return outline(blockX, blockZ);
        }

        // How much of the stony flats' ground replaces vanilla's in this column, 0-1 (MountainDensity): all of it inside 55% of the rim (without its
        // draw-back from rivers: that moves a long way in over a few blocks), smoothly less out to it, and none on vanilla's rivers (open()).
        public double flatness(int blockX, int blockZ) {
            if (kind != Kind.STONE_FLATS) {
                return 0;
            }
            Last last = LAST.get();
            if (last.mountain != this) {
                return smooth((1 - outline(blockX, blockZ, false)) / FLATS_BLEND) * (1 - opening(blockX, blockZ));
            }
            int slot = (blockX & 15) << 4 | blockZ & 15;
            long column = ChunkPos.toLong(blockX, blockZ);
            if (last.flatColumns[slot] != column) {
                last.flatColumns[slot] = column;
                last.flatness[slot] = smooth((1 - outline(blockX, blockZ, false)) / FLATS_BLEND) * (1 - opening(blockX, blockZ));
            }
            return last.flatness[slot];
        }

        // The stony flats' shave reaches within margin blocks of this column (to their outline's rim, rivers left out).
        public boolean shaves(int blockX, int blockZ, int margin) {
            return kind == Kind.STONE_FLATS && outline(blockX, blockZ, false) < 1 + (double) margin / radius;
        }

        // Distance from the middle over the radius, with a wandering rim: under 1 inside. The stony flats and badlands wander further and
        // slower, so they don't read as circles.
        private double outline(int blockX, int blockZ) {
            return outline(blockX, blockZ, true);
        }

        // opened: the stony flats' rim drawn in by rivers and the sea.
        private double outline(int blockX, int blockZ, boolean opened) {
            double dx = blockX - x, dz = blockZ - z, distance = Math.sqrt(dx * dx + dz * dz) / radius;
            boolean wide = kind == Kind.STONE_FLATS || kind == Kind.COLOURED_BADLANDS;
            return distance > (kind == Kind.MONTANE_JUNGLE ? 1.35 + (double) APRON / radius : 1.35) ? distance : distance + (wide ? 0.32 * noise(blockX, blockZ, 260, 6) : 0.13 * noise(blockX, blockZ, 150, 0))
                    + (kind == Kind.STONE_FLATS && opened ? OPEN * opening(blockX, blockZ) : 0);
        }

        // open() here, between the grid's points.
        private double opening(int blockX, int blockZ) {
            if (open == null) {
                return 0;
            }
            int side = (int) Math.round(Math.sqrt(open.length)), reach = (side - 1) * GRID / 2;
            double gx = MathHelper.clamp((blockX - x + reach) / (double) GRID, 0, side - 1.001), gz = MathHelper.clamp((blockZ - z + reach) / (double) GRID, 0, side - 1.001);
            int i = (int) gx, j = (int) gz;
            double fx = gx - i, fz = gz - j;
            return MathHelper.lerp(fz, MathHelper.lerp(fx, open[j * side + i], open[j * side + i + 1]),
                    MathHelper.lerp(fx, open[(j + 1) * side + i], open[(j + 1) * side + i + 1]));
        }

        // A mountain sinks to the ground round it where open() opens it (river valleys).
        private double compute(int blockX, int blockZ) {
            double height = shape(blockX, blockZ);
            return height <= 0 || kind == Kind.STONE_FLATS ? height : MathHelper.lerp(opening(blockX, blockZ), height, FOOT);
        }

        private double shape(int blockX, int blockZ) {
            if (kind == Kind.STONE_FLATS) {
                // plains-like ground: a few blocks of rise and fall round their level (flatness() says how much of it the land takes)
                return outline(blockX, blockZ, false) >= 1 ? 0 : top + 3 * noise(blockX, blockZ, 160, 2) + 1.2 * noise(blockX, blockZ, 40, 3) + 0.4 * noise(blockX, blockZ, 14, 4);
            }
            double d = outline(blockX, blockZ);
            if (kind == Kind.MONTANE_JUNGLE) {
                // foothills: rolling land rising from under the ground round it to 55% of the top at the rim, and the mountain standing on them
                // (the lift fades out by the rolling top, so that stays as it was)
                double lift = APRON_SHARE * top - FOOT + 6 * noise(blockX, blockZ, 90, 5) + 2 * noise(blockX, blockZ, 30, 6), out = (d - 1) * radius;
                if (out >= APRON) {
                    return 0;
                }
                return out >= 0 ? shoulders(FOOT) + lift * smooth((APRON - out) / APRON) : montane(blockX, blockZ, d) + lift * smooth((d - 0.25) / 0.75);
            }
            if (d >= 1) {
                return 0;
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
            // a massif that steepens towards the middle, long crests, and broad peaks that grow with the height (about 1.8 blocks a step up high, at most 6)
            double slope = 1 - d, ridge = 1 - Math.abs(noise(blockX, blockZ, 130, 1)), crest = 1 - Math.abs(noise(blockX, blockZ, 80, 2));
            double peak = Math.max(0, noise(blockX, blockZ, 60, 3)), high = slope * Math.sqrt(slope);
            return Math.min(MAX_TOP, FOOT + (top - FOOT) * (Math.pow(slope, 1.3) * (0.64 + 0.16 * ridge * ridge) + high * (0.2 * peak + 0.1 * crest * crest))
                    + 1.5 * noise(blockX, blockZ, 13, 4) * slope);
        }

        // The montane itself: the climb takes the outer 75%, running ahead and falling behind (spurs and valleys); the inner 25% is the rolling top.
        private double montane(int blockX, int blockZ, double d) {
            double climb = MathHelper.clamp((1 - d) / 0.75 + (0.14 * noise(blockX, blockZ, 130, 1) + 0.04 * noise(blockX, blockZ, 45, 2)) * Math.min(1, (1 - d) * 5), 0, 1);
            double height = FOOT + (top - FOOT) * MathHelper.lerp(0.5, climb, climb * climb * (3 - 2 * climb)) + (7 * noise(blockX, blockZ, 70, 3) + 3 * noise(blockX, blockZ, 23, 4)) * climb;
            return shoulders(height);
        }

        // Every 44 blocks of height a gentler stretch, then a steeper one.
        private static double shoulders(double height) {
            double step = height / SHOULDER, part = step - Math.floor(step);
            return MathHelper.lerp(0.35, height, SHOULDER * (Math.floor(step) + MathHelper.clamp(part * 2 - 0.5, 0, 1)));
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
    // Near a cell's edge the neighbouring cells' landforms may reach in: the one raising the ground highest wins.
    public static Mountain at(long seed, DensityFunction temperature, DensityFunction humidity, DensityFunction continents, DensityFunction erosion,
                              DensityFunction depth, DensityFunction ridges, int blockX, int blockZ) {
        int cellX = Math.floorDiv(blockX, CELL), cellZ = Math.floorDiv(blockZ, CELL);
        Last last = LAST.get();
        long cell = ChunkPos.toLong(cellX, cellZ);
        if (last.climate != temperature || last.seed != seed || last.cell != cell) {
            last.climate = temperature;
            last.seed = seed;
            last.cell = cell;
            last.mountain = cell(seed, cellX, cellZ, temperature, humidity, continents, erosion, depth, ridges);
            Arrays.fill(last.known, false);
            Arrays.fill(last.columns, ChunkPos.MARKER);
            Arrays.fill(last.flatColumns, ChunkPos.MARKER);
        }
        int inX = blockX - cellX * CELL, inZ = blockZ - cellZ * CELL;
        int sideX = inX < EDGE ? -1 : inX >= CELL - EDGE ? 1 : 0, sideZ = inZ < EDGE ? -1 : inZ >= CELL - EDGE ? 1 : 0;
        Mountain best = last.mountain;
        if (sideX == 0 && sideZ == 0) {
            return best;
        }
        double highest = best == null ? 0 : best.height(blockX, blockZ);
        for (int k = 0; k < 3; k++) {
            int dx = k == 1 ? 0 : sideX, dz = k == 0 ? 0 : sideZ;
            if (dx == 0 && dz == 0) {
                continue;
            }
            int slot = (dx + 1) * 3 + dz + 1;
            if (!last.known[slot]) {
                last.known[slot] = true;
                last.neighbours[slot] = cell(seed, cellX + dx, cellZ + dz, temperature, humidity, continents, erosion, depth, ridges);
            }
            Mountain other = last.neighbours[slot];
            if (other != null) {
                double ox = blockX - other.x, oz = blockZ - other.z, reach = other.reach();
                if (ox * ox + oz * oz < reach * reach) {
                    double height = other.height(blockX, blockZ);
                    if (height > highest) {
                        highest = height;
                        best = other;
                    }
                }
            }
        }
        return best;
    }

    // A cell's landform (made once, kept), or null.
    private static Mountain cell(long seed, int cellX, int cellZ, DensityFunction temperature, DensityFunction humidity, DensityFunction continents,
                                 DensityFunction erosion, DensityFunction depth, DensityFunction ridges) {
        long hash = seed ^ SALT ^ cellX * 341873128712L ^ cellZ * 132897987541L; // then splitmix64's finish
        hash = (hash ^ hash >>> 30) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ hash >>> 27) * 0x94D049BB133111EBL;
        hash ^= hash >>> 31;
        if ((hash & 0xFFFF) >= MONTANE_CHANCE * 0x10000) {
            return null;
        }
        long key = seed * 31 + ChunkPos.toLong(cellX, cellZ);
        Optional<Mountain> mountain = CELLS.get(key);
        if (mountain == null) {
            if (CELLS.size() > CACHE_SIZE) {
                CELLS.clear(); // shortcut: dropped wholesale, the cells in use get made again; make it an LRU if profiling shows the refill costing
            }
            mountain = Optional.ofNullable(create(hash, cellX, cellZ, temperature, humidity, continents, erosion, depth, ridges));
            CELLS.put(key, mountain);
        }
        return mountain.orElse(null);
    }

    // How far from its middle a landform of this kind and radius can raise the ground: its wandering rim, and the montane's foothills.
    private static double reach(Kind kind, int radius) {
        boolean wide = kind == Kind.STONE_FLATS || kind == Kind.COLOURED_BADLANDS;
        return radius * (wide ? 1.32 : 1.13) + (kind == Kind.MONTANE_JUNGLE ? APRON : 0);
    }

    private static Mountain create(long hash, int cellX, int cellZ, DensityFunction temperature, DensityFunction humidity, DensityFunction continents,
                                   DensityFunction erosion, DensityFunction depth, DensityFunction ridges) {
        Random random = Random.create(hash);
        int room = CELL - 2 * MARGIN, x = cellX * CELL + MARGIN + random.nextInt(room), z = cellZ * CELL + MARGIN + random.nextInt(room);
        Kind kind = kind(x, z, temperature, humidity, continents);
        if (kind == null || kind != Kind.MONTANE_JUNGLE && (hash & 0xFFFF) >= CHANCE * 0x10000) { // the montane tries in 99% of its cells, the rest in 90%
            return null;
        }
        int radius = random.nextInt(81), top = random.nextInt(13); // the jungle's and alpine's draws first, as before the other kinds
        double shift = random.nextDouble() * 1000;
        return switch (kind) {
            case MONTANE_JUNGLE, ALPINE_TAIGA -> {
                // of a few spots of the cell with this climate, the one with the least river and sea under it, so rivers mostly run round the foot
                int size = kind == Kind.MONTANE_JUNGLE ? 400 + radius : 440 + radius * 4 / 3;
                double least = wet(x, z, size, continents, erosion, ridges);
                for (int i = 0; i < MOUNTAIN_TRIES && least > 0; i++) {
                    int tryX = cellX * CELL + MARGIN + random.nextInt(room), tryZ = cellZ * CELL + MARGIN + random.nextInt(room);
                    if (kind(tryX, tryZ, temperature, humidity, continents) == kind) {
                        double wet = wet(tryX, tryZ, size, continents, erosion, ridges);
                        if (wet < least) {
                            least = wet;
                            x = tryX;
                            z = tryZ;
                        }
                    }
                }
                float[] open = open(x, z, size, reach(kind, size), VALLEY, continents, erosion, ridges);
                int side = (int) Math.round(Math.sqrt(open.length));
                yield open[side / 2 * side + side / 2] >= MIDDLE_OPEN ? null : new Mountain(kind, x, z, size, kind == Kind.MONTANE_JUNGLE ? 240 + top * 2 : 295 + top, shift, open);
            }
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
                int flatsTop = 66 + top / 3; // near sea level, like plains
                yield (best <= WINDSWEPT_BAND || random.nextFloat() < FLATS_CHANCE) && fits(x, z, size, flatsTop, depth) && random.nextFloat() < FLATS_KEEP ? new Mountain(kind, x, z, size, flatsTop, shift, open(x, z, size, reach(kind, size), BANK, continents, erosion, ridges)) : null;
            }
            case COLOURED_BADLANDS -> random.nextFloat() < BADLANDS_CHANCE ? new Mountain(kind, x, z, 260 + radius * 4 / 3, 125 + top * 3, shift, null) : null;
        };
    }

    // How open a footprint is every 8 blocks (out to 1.4 radii or its reach, past its wandering rim): 1 on vanilla's rivers and sea and a few blocks
    // round them, falling away over ramp blocks (a chamfer distance over the grid), so the valleys' sides are as wide as asked.
    private static float[] open(int x, int z, int radius, double extent, int ramp, DensityFunction continents, DensityFunction erosion, DensityFunction ridges) {
        int reach = (int) Math.max(radius * 1.4, extent + GRID) / GRID * GRID, side = 2 * reach / GRID + 1;
        float[] distance = new float[side * side];
        for (int j = 0; j < side; j++) {
            for (int i = 0; i < side; i++) {
                distance[j * side + i] = water(new DensityFunction.UnblendedNoisePos(x - reach + i * GRID, 0, z - reach + j * GRID), continents, erosion, ridges) ? 0 : Float.MAX_VALUE;
            }
        }
        float straight = GRID, diagonal = (float) (GRID * Math.sqrt(2));
        for (int step = 1; step >= -1; step -= 2) { // forwards, then backwards
            for (int j = step > 0 ? 0 : side - 1; j >= 0 && j < side; j += step) {
                for (int i = step > 0 ? 0 : side - 1; i >= 0 && i < side; i += step) {
                    float best = distance[j * side + i];
                    if (i - step >= 0 && i - step < side) {
                        best = Math.min(best, distance[j * side + i - step] + straight);
                    }
                    if (j - step >= 0 && j - step < side) {
                        int row = (j - step) * side;
                        best = Math.min(best, distance[row + i] + straight);
                        if (i > 0) {
                            best = Math.min(best, distance[row + i - 1] + diagonal);
                        }
                        if (i + 1 < side) {
                            best = Math.min(best, distance[row + i + 1] + diagonal);
                        }
                    }
                    distance[j * side + i] = best;
                }
            }
        }
        for (int k = 0; k < distance.length; k++) {
            distance[k] = (float) (1 - Mountain.smooth((distance[k] - BANK_FLOOR) / ramp));
        }
        return distance;
    }

    // Vanilla has a river or the sea here: weirdness near 0 (its valleys) where it makes rivers (not mid and far inland with low erosion:
    // its mountains), or continentalness out past the beaches.
    private static boolean water(DensityFunction.NoisePos pos, DensityFunction continents, DensityFunction erosion, DensityFunction ridges) {
        double land = continents.sample(pos);
        return land < SEA || Math.abs(ridges.sample(pos)) < RIVER && !(land > 0.03 && erosion.sample(pos) < -0.375);
    }

    // The share of a footprint's middle (25 points out to 0.7 radii) over vanilla's rivers or sea.
    private static double wet(int x, int z, int radius, DensityFunction continents, DensityFunction erosion, DensityFunction ridges) {
        int wet = 0;
        for (int i = 0; i < 25; i++) {
            double distance = i == 0 ? 0 : i <= 8 ? 0.35 : 0.7, angle = i * Math.PI / (i <= 8 ? 4 : 8);
            int px = x + (int) (Math.cos(angle) * radius * distance), pz = z + (int) (Math.sin(angle) * radius * distance);
            wet += water(new DensityFunction.UnblendedNoisePos(px, 0, pz), continents, erosion, ridges) ? 1 : 0;
        }
        return wet / 25.0;
    }

    // How far from windswept hills' erosion the land just past a rim of this size gets at its nearest (of 12 points round it).
    // Flats only where vanilla's land (its height estimate) mostly lies near their top: over sea on one side and a mountain on the other
    // they raised a mound out of the water and sliced the mountain off.
    private static boolean fits(int x, int z, int radius, int top, DensityFunction depth) {
        int reach = (int) (radius * 0.8), all = 0, off = 0;
        for (int dx = -reach; dx <= reach; dx += 24) {
            for (int dz = -reach; dz <= reach; dz += 24) {
                if (dx * dx + dz * dz <= reach * reach) {
                    all++;
                    if (Math.abs(64 + 128 * depth.sample(new DensityFunction.UnblendedNoisePos(x + dx, 64, z + dz)) - top) > MISFIT) {
                        off++;
                    }
                }
            }
        }
        return off <= MISFIT_SHARE * all;
    }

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
