package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.world.gen.densityfunction.DensityFunction;

import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.concurrent.ConcurrentHashMap;

// Calcite cliffs (like the white cliffs of Dover): a strip along a warm coast (vanilla's warm temperature band, savanna / jungle climate), one
// in 0.66 of the 1024-block cells where the cell's spot lies on a coast. The strip runs along the shoreline (found from vanilla's ground estimate:
// where it crosses y 60 going inland), 300-460 blocks long and 130-170 deep. Inside, the land is raised to a rolling top at y 92-108 that falls
// steeply into the water where vanilla's ground drops under sea level and slopes gently down to vanilla's land inland; its ends fade out too.
// MountainDensity raises the terrain, ModBiomes lays the biome over the raised part, CalciteCliffsFeature turns all of it under the grass to calcite.
public final class CalciteCliffs {

    private static final int CELL = 1024, MIN = 150, MAX = 230, TOP = 100; // radius: half the strip's length
    private static final float CHANCE = 0.66F;
    private static final long SALT = 0xCA1C17EL;
    private static final double WARM = 0.2, HOT = 0.55; // vanilla's warm temperature band (over it: desert)
    private static final double SHORE = 57, DROP = 7; // the face: vanilla's ground from 57 to 64 rises to the top (3 made a sheer wall)
    private static final double FACE = 20, INLAND_DROP = 0.4; // past this far inland, water (rivers, lakes) gets a slope instead of a face: wider by this a block
    private static final double LINE = 60; // the shoreline: where vanilla's ground crosses this going inland
    private static final double INLAND = 0.9, ENDS = 0.35, SEAWARD = 40; // the inland slope's share of the depth, the ends' share of the length, how far past the shoreline it may raise land
    private static final double COVER = 0.15; // the biome covers where the land is raised this much of the way
    private static final double WANDER = 0.06, DITHER = 0.1; // the edge's wander and dithered band (each about 6-12 blocks inland)
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(SALT));
    private static final Map<Long, Coast> COASTS = new ConcurrentHashMap<>();
    private static final Coast NONE = new Coast(0, 0, 0, 0, 0);

    // A strip's shoreline point, its inland direction and depth (0: none).
    private record Coast(double x, double z, double nx, double nz, double depth) {
    }

    private CalciteCliffs() {
    }

    // How far this column is raised to the cliffs' top, 0-1 (0: not at all). ground: vanilla's estimate of its ground here.
    public static double raise(long seed, DensityFunction temperature, DensityFunction depth, int x, int z, DoubleSupplier ground) { // ground: sampled only inside a strip (costly)
        ModBiomes.Blob blob = ModBiomes.blob(seed ^ SALT, x, z, CELL, CHANCE, MIN, MAX);
        if (blob == null || Math.abs(x - blob.x()) > MAX * 1.5 || Math.abs(z - blob.z()) > MAX * 1.5) {
            return 0;
        }
        Coast coast = coast(blob, temperature, depth);
        if (coast.depth() <= 0) {
            return 0;
        }
        double dx = x - coast.x(), dz = z - coast.z(), across = dx * coast.nx() + dz * coast.nz(), along = Math.abs(dz * coast.nx() - dx * coast.nz());
        if (along >= blob.radius() || across >= coast.depth() || across <= -SEAWARD) {
            return 0;
        }
        return smooth((blob.radius() - along) / (ENDS * blob.radius())) * smooth((coast.depth() - across) / (INLAND * coast.depth()))
                * smooth((SEAWARD + across) / (SEAWARD / 2)) * smooth((ground.getAsDouble() - SHORE) / (DROP + Math.max(0, across - FACE) * INLAND_DROP));
    }

    // The cliffs' ground in this column, or 0 where they don't raise it.
    public static double height(long seed, DensityFunction temperature, DensityFunction depth, int x, int z, DoubleSupplier ground) {
        double raise = raise(seed, temperature, depth, x, z, ground);
        return raise <= 0 ? 0 : MathHelper.lerp(raise, ground.getAsDouble(), TOP + 6 * NOISE.sample(x / 70.0, z / 70.0) + 2 * NOISE.sample(x / 23.0, z / 23.0));
    }

    // The biome's edge wanders and is dithered (per biome cell) over a few blocks, so the biomes blend into each other, not meet on a straight line.
    public static boolean covers(long seed, DensityFunction temperature, DensityFunction depth, int x, int z) {
        double dither = ((MathHelper.hashCode(x >> 2, 0, z >> 2) >>> 24 & 0xFF) / 255.0 - 0.5) * DITHER;
        return raise(seed, temperature, depth, x, z, () -> ground(depth, x, z)) > COVER + WANDER * NOISE.sample(x / 32.0 + 512, z / 32.0) + dither;
    }

    // Vanilla's estimate of the ground here (its depth function is 0 about at its surface, falling 1/128 a block).
    public static double ground(DensityFunction depth, int x, int z) {
        return 64 + 128 * depth.sample(new DensityFunction.UnblendedNoisePos(x, 64, z));
    }

    // The blob's coast, made once: warm at its middle, the ground's slope there gives the inland direction, the shoreline is where the ground
    // crosses y 60 along it (within a quarter of the radius, so the strip stays inside its cell), with sea 48 blocks out from it and land 48 blocks in.
    private static Coast coast(ModBiomes.Blob blob, DensityFunction temperature, DensityFunction depth) {
        Coast coast = COASTS.get(blob.hash());
        if (coast == null) {
            if (COASTS.size() > 4096) {
                COASTS.clear(); // shortcut: dropped wholesale, the blobs in use get worked out again; make it an LRU if profiling shows the refill costing
            }
            coast = find(blob, temperature, depth);
            COASTS.put(blob.hash(), coast);
        }
        return coast;
    }

    private static Coast find(ModBiomes.Blob blob, DensityFunction temperature, DensityFunction depth) {
        double warmth = temperature.sample(new DensityFunction.UnblendedNoisePos(blob.x(), 0, blob.z()));
        if (warmth < WARM || warmth >= HOT) {
            return NONE;
        }
        int x = blob.x(), z = blob.z();
        double gx = ground(depth, x + 32, z) - ground(depth, x - 32, z), gz = ground(depth, x, z + 32) - ground(depth, x, z - 32), length = Math.sqrt(gx * gx + gz * gz);
        if (length < 2) {
            return NONE; // flat: no clear coast
        }
        double nx = gx / length, nz = gz / length;
        for (int t = -blob.radius() / 4; t <= blob.radius() / 4; t += 4) {
            double sx = x + nx * t, sz = z + nz * t;
            if (ground(depth, (int) (sx - nx * 4), (int) (sz - nz * 4)) < LINE && ground(depth, (int) sx, (int) sz) >= LINE) {
                boolean sea = ground(depth, (int) (sx - nx * 48), (int) (sz - nz * 48)) < SHORE - 5, land = ground(depth, (int) (sx + nx * 48), (int) (sz + nz * 48)) > 63;
                return sea && land ? new Coast(sx, sz, nx, nz, 130 + (blob.hash() >>> 8 & 15) * 8 / 3) : NONE;
            }
        }
        return NONE;
    }

    private static double smooth(double t) {
        t = MathHelper.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
