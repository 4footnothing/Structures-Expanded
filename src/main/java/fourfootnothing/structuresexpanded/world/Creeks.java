package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.gen.densityfunction.DensityFunction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Where the creeks run (shared by ModBiomes, which lays the creek biome over them, and CreekFeature, which cuts them). Each 192-block
// grid cell may start one on low land (vanilla's height estimate y 64-69.5, mild climate): it follows the land downhill, meandering,
// until it runs into a river, lake or the sea (the estimate under sea level, and on until it is well under; then on until the real terrain
// there is under water too, as the estimate can be 10 blocks off); one that doesn't get there within 240 + 60 blocks isn't made, so every
// creek ends in other water. Up to two side creeks branch off it uphill. The water (top y 62) widens from 1 block at the head
// to 4 at the mouth; side creeks join at the width the creek has there.
public final class Creeks {

    public static final int WATER_TOP = 62; // sea level's water
    public static final int REACH = 40; // the furthest find() looks (CreekFeature's valleys reach this far)
    private static final int CELL = 192, STEP = 6, STEPS = 40, BRANCH_STEPS = 17, CACHE_SIZE = 4096, SOURCE_TRIES = 3, INTO_WATER = 10;
    private static final int REAL_WATER = 58; // sampled block by block, the ground this low is under water (the real, smoothed terrain fills narrow channels a little)
    private static final double SOURCE_LOW = 64, SOURCE_HIGH = 69.5, WATER = 61.5, DEEP = 58, HIGHEST = 71;
    private static final float CHANCE = 0.75F, PLAIN = 0.5F; // PLAIN: the share of creeks with no mud, sugar cane or lily pads (a small river)
    private static final long SALT = 0xC2EE6L;
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(SALT));
    private static final Map<Long, List<Line>> NETWORKS = new ConcurrentHashMap<>();
    private static final ThreadLocal<Cache> CACHE = ThreadLocal.withInitial(Cache::new);

    private Creeks() {
    }

    // The land a world's creeks follow: vanilla's height estimate (its depth function falls 1/128 a block and is 0 about at the surface),
    // or our landform's height where higher (the stony flats: blended into it as their terrain is).
    public record Land(long seed, DensityFunction depth, DensityFunction temperature, DensityFunction humidity, DensityFunction continents,
                       DensityFunction erosion, DensityFunction ridges) {

        public double ground(int x, int z) {
            double estimate = 64 + 128 * depth.sample(new DensityFunction.UnblendedNoisePos(x, 64, z));
            Mountains.Mountain mountain = Mountains.at(seed, temperature, humidity, continents, erosion, depth, ridges, x, z);
            return mountain == null ? estimate : mountain.kind() == Mountains.Kind.STONE_FLATS ? MathHelper.lerp(mountain.flatness(x, z), estimate, mountain.height(x, z))
                    : Math.max(estimate, mountain.height(x, z));
        }

        // Inside a stony flats' biome (their rock is laid after the creek is cut: the surface is still grass then).
        public boolean flats(int x, int z) {
            Mountains.Mountain mountain = Mountains.at(seed, temperature, humidity, continents, erosion, depth, ridges, x, z);
            return mountain != null && mountain.kind() == Mountains.Kind.STONE_FLATS && mountain.covers(x, z);
        }

        // A line with a point whose valley (REACH round it) would cut into a calcite cliff: the cut carved whole cliffs into funnels.
        private boolean cliffs(List<double[]> points) {
            for (double[] point : points) {
                int x = (int) Math.floor(point[0]), z = (int) Math.floor(point[1]);
                for (int[] d : new int[][] {{0, 0}, {REACH, 0}, {-REACH, 0}, {0, REACH}, {0, -REACH}}) {
                    int px = x + d[0], pz = z + d[1];
                    if (CalciteCliffs.raise(seed, temperature, depth, px, pz, () -> CalciteCliffs.ground(depth, px, pz)) > 0) {
                        return true;
                    }
                }
            }
            return false;
        }

        // Neither snowy nor desert-hot (vanilla's temperature bands).
        private boolean mild(double x, double z) {
            double warmth = temperature.sample(new DensityFunction.UnblendedNoisePos((int) x, 0, (int) z));
            return warmth > -0.45 && warmth < 0.55;
        }
    }

    // The nearest creek to a column: blocks to its middle line and the water's half-width there (under 0.5: dry); plain: a creek (with its
    // side creeks) like a small vanilla river, without mud, sugar cane or lily pads.
    public record Hit(double distance, double halfWidth, boolean plain) {
        static final Hit NONE = new Hit(Double.MAX_VALUE, 0, false);
    }

    // One stretch of a creek, from its head to where it ends; along: 0 at a creek's head, 1 at its mouth.
    private record Line(float[] xs, float[] zs, float[] along, int minX, int minZ, int maxX, int maxZ) {

        static Line of(List<double[]> points) {
            int n = points.size();
            float[] xs = new float[n], zs = new float[n], along = new float[n];
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (int i = 0; i < n; i++) {
                double[] p = points.get(i);
                xs[i] = (float) p[0];
                zs[i] = (float) p[1];
                along[i] = (float) p[2];
                minX = Math.min(minX, (int) Math.floor(p[0]) - REACH);
                minZ = Math.min(minZ, (int) Math.floor(p[1]) - REACH);
                maxX = Math.max(maxX, (int) Math.ceil(p[0]) + REACH);
                maxZ = Math.max(maxZ, (int) Math.ceil(p[1]) + REACH);
            }
            return new Line(xs, zs, along, minX, minZ, maxX, maxZ);
        }
    }

    private static final class Cache {
        final long[] keys = new long[16];
        final Hit[] hits = new Hit[16];
    }

    // The nearest creek within REACH blocks (Hit.NONE if none). The biome source asks each column at every height: a chunk's 16 biome
    // columns are kept per thread.
    public static Hit find(Land land, int x, int z) {
        Cache cache = CACHE.get();
        int slot = (x >> 2 & 3) << 2 | z >> 2 & 3; // by 4-block cell: the biome source always asks a cell's middle (x & 3 is always 2)
        long key = ((long) x << 32 ^ z & 0xFFFFFFFFL) ^ land.seed() * 0x9E3779B97F4A7C15L;
        if (cache.keys[slot] == key && cache.hits[slot] != null) {
            return cache.hits[slot];
        }
        double best = REACH * REACH, along = 0;
        boolean plain = false;
        int cellX = Math.floorDiv(x, CELL), cellZ = Math.floorDiv(z, CELL);
        for (int dx = -2; dx <= 2; dx++) { // a creek reaches at most 348 blocks past its cell, 384 with REACH
            for (int dz = -2; dz <= 2; dz++) {
                for (Line line : network(land, cellX + dx, cellZ + dz)) {
                    if (x < line.minX() || x > line.maxX() || z < line.minZ() || z > line.maxZ()) {
                        continue;
                    }
                    for (int i = 0; i + 1 < line.xs().length; i++) {
                        double x0 = line.xs()[i], z0 = line.zs()[i], ex = line.xs()[i + 1] - x0, ez = line.zs()[i + 1] - z0;
                        double u = MathHelper.clamp(((x - x0) * ex + (z - z0) * ez) / Math.max(1e-6, ex * ex + ez * ez), 0, 1);
                        double px = x0 + u * ex - x, pz = z0 + u * ez - z, d = px * px + pz * pz;
                        if (d < best) {
                            best = d;
                            along = MathHelper.lerp(u, line.along()[i], line.along()[i + 1]);
                            plain = plain(land.seed(), cellX + dx, cellZ + dz);
                        }
                    }
                }
            }
        }
        Hit hit = best >= REACH * REACH ? Hit.NONE
                : new Hit(Math.sqrt(best), (0.5 + 1.5 * Math.sqrt(along)) * (0.88 + 0.12 * NOISE.sample(x / 40.0, z / 40.0)), plain);
        cache.keys[slot] = key;
        cache.hits[slot] = hit;
        return hit;
    }

    private static boolean plain(long seed, int cellX, int cellZ) {
        return Random.create(seed ^ SALT * 31 ^ ((long) cellX << 32 ^ cellZ & 0xFFFFFFFFL) * 0x9E3779B97F4A7C15L).nextFloat() < PLAIN;
    }

    // A cell's creek and its side creeks (traced once, then kept).
    private static List<Line> network(Land land, int cellX, int cellZ) {
        long key = land.seed() * 31 + ((long) cellX << 32 ^ cellZ & 0xFFFFFFFFL);
        List<Line> lines = NETWORKS.get(key);
        if (lines == null) {
            if (NETWORKS.size() > CACHE_SIZE) {
                NETWORKS.clear(); // shortcut: dropped wholesale, a few hundred cells get traced again; make it an LRU if profiling shows the retracing costing
            }
            lines = trace(land, cellX, cellZ);
            NETWORKS.put(key, lines);
        }
        return lines;
    }

    private static List<Line> trace(Land land, int cellX, int cellZ) {
        long hash = land.seed() ^ SALT ^ cellX * 341873128712L ^ cellZ * 132897987541L; // then splitmix64's finish
        hash = (hash ^ hash >>> 30) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ hash >>> 27) * 0x94D049BB133111EBL;
        Random random = Random.create(hash ^ hash >>> 31);
        if (random.nextFloat() >= CHANCE) {
            return List.of();
        }
        for (int i = 0; i < SOURCE_TRIES; i++) {
            int x = cellX * CELL + random.nextInt(CELL), z = cellZ * CELL + random.nextInt(CELL);
            double ground = land.ground(x, z);
            if (ground < SOURCE_LOW || ground > SOURCE_HIGH || !land.mild(x, z)) {
                continue;
            }
            List<double[]> main = downhill(land, x, z, shift(land.seed()));
            if (main == null || land.cliffs(main)) {
                continue;
            }
            List<Line> lines = new ArrayList<>();
            lines.add(Line.of(main));
            for (int b = random.nextInt(3); b > 0; b--) {
                List<double[]> branch = branch(land, main, random);
                if (branch != null && !land.cliffs(branch)) {
                    lines.add(Line.of(branch));
                }
            }
            return List.copyOf(lines);
        }
        return List.of();
    }

    // From the head down the land's slope (keeping some of its heading, bent by a slow meander) until it is well into water (the estimate
    // under y 58, or 30 blocks in: the estimate is a few blocks off the real ground);
    // null if it climbs, leaves the mild climate or gives out first. Each point: x, z, along.
    private static List<double[]> downhill(Land land, double x, double z, double shift) {
        List<double[]> points = new ArrayList<>();
        double headingX = 0, headingZ = 0, lowest = Double.MAX_VALUE;
        int mouth = -1;
        for (int step = 0; step <= STEPS; step++) {
            points.add(new double[] {x, z, 0});
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            double ground = land.ground(bx, bz);
            if (ground < WATER || mouth >= 0) {
                mouth = mouth < 0 ? step : mouth;
                if (ground < DEEP || step - mouth >= 5) {
                    if (!intoWater(land, points, headingX, headingZ)) {
                        return null;
                    }
                    for (int i = 0; i < points.size(); i++) {
                        points.get(i)[2] = Math.min(1, i / (double) Math.max(1, mouth));
                    }
                    return points;
                }
            } else if (ground > lowest + 1.5 || ground > HIGHEST || !land.mild(x, z)) {
                return null; // uphill out of a dip, onto high ground or into snow / desert
            }
            lowest = Math.min(lowest, ground);
            double slopeX = land.ground(bx + 4, bz) - land.ground(bx - 4, bz), slopeZ = land.ground(bx, bz + 4) - land.ground(bx, bz - 4);
            double length = Math.hypot(slopeX, slopeZ);
            double dirX = (length > 1e-3 ? -slopeX / length : 0) + 0.6 * headingX, dirZ = (length > 1e-3 ? -slopeZ / length : 0) + 0.6 * headingZ;
            double bend = 0.7 * NOISE.sample(x / 50.0 + shift, z / 50.0 - shift), cos = Math.cos(bend), sin = Math.sin(bend);
            double turnedX = dirX * cos - dirZ * sin, turnedZ = dirX * sin + dirZ * cos, norm = Math.hypot(turnedX, turnedZ);
            if (norm < 1e-6) {
                return null; // flat with no heading yet
            }
            headingX = turnedX / norm;
            headingZ = turnedZ / norm;
            x += headingX * STEP;
            z += headingZ * STEP;
        }
        return null;
    }

    // On from the estimate's water until the real terrain is under water too, straight ahead (ending there: a step more may cross a narrow
    // river onto its far bank); false if it isn't within
    // INTO_WATER steps. Without the terrain (no overworld loaded yet) the estimate stands.
    private static boolean intoWater(Land land, List<double[]> points, double headingX, double headingZ) {
        MountainDensity terrain = MountainDensity.of(land.seed());
        if (terrain == null) {
            return true;
        }
        double[] last = points.getLast();
        double x = last[0], z = last[1];
        for (int step = 0; step <= INTO_WATER; step++) {
            if (terrain.ground((int) Math.floor(x), (int) Math.floor(z)) <= REAL_WATER) {
                return true;
            }
            x += headingX * STEP;
            z += headingZ * STEP;
            points.add(new double[] {x, z, 0});
        }
        return false;
    }

    // A side creek: from a point on the land part of the creek, up and away at 35-65 degrees to its upstream side, as long as the land
    // keeps rising gently; at least 4 steps. Points run from its head to the junction.
    private static List<double[]> branch(Land land, List<double[]> main, Random random) {
        int land0 = 0;
        while (land0 + 1 < main.size() && main.get(land0 + 1)[2] < 1) {
            land0++;
        }
        if (land0 < 4) {
            return null;
        }
        int at = land0 / 4 + random.nextInt(Math.max(1, land0 / 2));
        double[] junction = main.get(at), above = main.get(at - 1);
        double upX = above[0] - junction[0], upZ = above[1] - junction[1], length = Math.hypot(upX, upZ);
        double turn = (random.nextBoolean() ? 1 : -1) * (0.6 + 0.5 * random.nextDouble()), offset = random.nextDouble() * 100;
        double baseX = (upX * Math.cos(turn) - upZ * Math.sin(turn)) / length, baseZ = (upX * Math.sin(turn) + upZ * Math.cos(turn)) / length;
        double floor = land.ground((int) Math.floor(junction[0]), (int) Math.floor(junction[1])) - 0.5;
        List<double[]> points = new ArrayList<>();
        points.add(new double[] {junction[0], junction[1], 0});
        double x = junction[0], z = junction[1];
        for (int step = 0; step < BRANCH_STEPS; step++) {
            double bend = 0.5 * NOISE.sample(x / 40.0 + offset, z / 40.0 - offset), cos = Math.cos(bend), sin = Math.sin(bend);
            double nx = x + (baseX * cos - baseZ * sin) * STEP, nz = z + (baseX * sin + baseZ * cos) * STEP;
            double ground = land.ground((int) Math.floor(nx), (int) Math.floor(nz));
            if (ground < floor || ground > SOURCE_HIGH || !land.mild(nx, nz)) {
                break;
            }
            points.add(new double[] {nx, nz, 0});
            x = nx;
            z = nz;
        }
        if (points.size() < 5) {
            return null;
        }
        List<double[]> reversed = new ArrayList<>(points.reversed());
        double end = 0.7 * junction[2];
        for (int i = 0; i < reversed.size(); i++) {
            reversed.get(i)[2] = end * i / (reversed.size() - 1);
        }
        return reversed;
    }

    private static double shift(long seed) {
        return (seed >>> 40) / 65536.0; // 0-256: each world its own meanders
    }
}
