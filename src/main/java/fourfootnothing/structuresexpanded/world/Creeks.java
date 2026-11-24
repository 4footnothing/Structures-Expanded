package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.world.gen.densityfunction.DensityFunction;

// Where the creeks run (shared by ModBiomes, which lays the creek biome over them, and CreekFeature, which cuts them): the zero line of a
// warped noise (bends every 100-300 blocks), switched on over about 40% of the land by a slow mask and only where the ground is low
// enough for sea-level water (vanilla's height estimate, or our landform's height where higher). Water 2-4 blocks wide, top at y 62.
public final class Creeks {

    public static final int WATER_TOP = 62; // sea level's water
    private static final int HIGHEST = 70, LOWEST = 63; // creeks fade out as the ground climbs to HIGHEST or sinks to LOWEST
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0xC2EE6L));

    private Creeks() {
    }

    // Blocks from this column to the creek line (MAX_VALUE where the mask is off). The biome source asks each column at every height:
    // the last 16 columns a thread asked about are kept.
    public static double distance(long seed, int x, int z) {
        Cache cache = CACHE.get();
        int slot = (x & 3) << 2 | z & 3;
        long key = ((long) x << 32 ^ z & 0xFFFFFFFFL) ^ seed * 0x9E3779B97F4A7C15L;
        if (cache.keys[slot] == key && cache.filled[slot]) {
            return cache.values[slot];
        }
        double distance = Double.MAX_VALUE;
        if (mask(seed, x, z) > 0) {
            double here = line(seed, x, z), dx = line(seed, x + 1, z) - here, dz = line(seed, x, z + 1) - here;
            distance = Math.abs(here) / Math.max(1e-4, Math.sqrt(dx * dx + dz * dz));
        }
        cache.keys[slot] = key;
        cache.values[slot] = distance;
        cache.filled[slot] = true;
        return distance;
    }

    private static final class Cache {
        final long[] keys = new long[16];
        final double[] values = new double[16];
        final boolean[] filled = new boolean[16];
    }

    private static final ThreadLocal<Cache> CACHE = ThreadLocal.withInitial(Cache::new);

    // Half-width of the water here (under 0.5: no creek): the mask and the ground's height taper it off at a creek's ends, on high
    // ground and where the ground is about at sea level (lakes and rivers already lie there).
    public static double halfWidth(long seed, int x, int z, double ground) {
        double s = shift(seed);
        double wide = 1.1 + 0.9 * (0.5 + 0.5 * NOISE.sample(x / 50.0 + s, z / 50.0 + 211.3));
        double height = Math.min(MathHelper.clamp((HIGHEST - ground) / 5, 0, 1), MathHelper.clamp((ground - LOWEST) / 2, 0, 1));
        return wide * Math.min(1, mask(seed, x, z) / 0.15) * height;
    }

    // Vanilla's ground height estimate: its depth function falls 1/128 a block and is 0 about at the surface.
    public static double ground(DensityFunction depth, int x, int z) {
        return 64 + 128 * depth.sample(new DensityFunction.UnblendedNoisePos(x, 64, z));
    }

    private static double mask(long seed, int x, int z) {
        double s = shift(seed);
        return NOISE.sample(x / 900.0 - s, z / 900.0 + s) - 0.1;
    }

    private static double line(long seed, int x, int z) {
        double s = shift(seed);
        double wx = x + 40 * NOISE.sample(x / 120.0 + s, z / 120.0 + 57.1), wz = z + 40 * NOISE.sample(x / 120.0 - 93.7, z / 120.0 - s);
        return NOISE.sample(wx / 320.0 + s, wz / 320.0 - s);
    }

    private static double shift(long seed) {
        return (seed >>> 40) / 65536.0; // 0-256: each world its own creeks
    }
}
