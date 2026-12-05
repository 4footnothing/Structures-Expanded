package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.world.gen.densityfunction.DensityFunction;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Calcite cliffs (like the white cliffs of Dover): small blobs (radius 40-64, in 0.6 of the 448-block cells) on cold coasts, where vanilla's
// land meets the sea in its cold temperature band (grass, not snow). Inside, the land is raised to a rolling top at y 92-108 that falls
// sharply into the water where vanilla's ground estimate drops under sea level, and slopes down to vanilla's land over the inland rim.
// MountainDensity raises the terrain, ModBiomes lays the biome over the raised part, CalciteCliffsFeature turns all of it under the grass to calcite.
public final class CalciteCliffs {

    private static final int CELL = 448, MIN = 40, MAX = 64, TOP = 100;
    private static final float CHANCE = 0.6F;
    private static final long SALT = 0xCA1C17EL;
    private static final double COLD = -0.15, FROZEN = -0.45; // vanilla's cold temperature band (under it: snowy)
    private static final double SHORE = 57, DROP = 3; // the face: vanilla's ground from 57 to 60 (just under sea level) rises to the top
    private static final double RIM = 0.45; // the inland slope: the outer share of the radius
    private static final double COVER = 0.15; // the biome covers where the land is raised this much of the way
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(SALT));
    private static final Map<Long, Boolean> COASTS = new ConcurrentHashMap<>(); // whether each blob lies on a cold coast

    private CalciteCliffs() {
    }

    // How far this column is raised to the cliffs' top, 0-1 (0: not at all). ground: vanilla's estimate of its ground here.
    public static double raise(long seed, DensityFunction temperature, DensityFunction depth, int x, int z, double ground) {
        ModBiomes.Blob blob = ModBiomes.blob(seed ^ SALT, x, z, CELL, CHANCE, MIN, MAX);
        if (blob == null) {
            return 0;
        }
        double ratio = blob.ratio(x, z);
        if (ratio >= 1 || !coast(blob, temperature, depth)) {
            return 0;
        }
        return smooth((1 - ratio) / RIM) * smooth((ground - SHORE) / DROP);
    }

    // The cliffs' ground in this column, or 0 where they don't raise it.
    public static double height(long seed, DensityFunction temperature, DensityFunction depth, int x, int z, double ground) {
        double raise = raise(seed, temperature, depth, x, z, ground);
        return raise <= 0 ? 0 : MathHelper.lerp(raise, ground, TOP + 6 * NOISE.sample(x / 70.0, z / 70.0) + 2 * NOISE.sample(x / 23.0, z / 23.0));
    }

    public static boolean covers(long seed, DensityFunction temperature, DensityFunction depth, int x, int z) {
        return raise(seed, temperature, depth, x, z, ground(depth, x, z)) > COVER;
    }

    // Vanilla's estimate of the ground here (its depth function is 0 about at its surface, falling 1/128 a block).
    public static double ground(DensityFunction depth, int x, int z) {
        return 64 + 128 * depth.sample(new DensityFunction.UnblendedNoisePos(x, 64, z));
    }

    // In the cold band at its middle, with both sea and land round it (of 12 points at 0.8 of its radius, 3 or more of each).
    private static boolean coast(ModBiomes.Blob blob, DensityFunction temperature, DensityFunction depth) {
        Boolean coast = COASTS.get(blob.hash());
        if (coast == null) {
            if (COASTS.size() > 4096) {
                COASTS.clear(); // shortcut: dropped wholesale, the blobs in use get checked again
            }
            double warmth = temperature.sample(new DensityFunction.UnblendedNoisePos(blob.x(), 0, blob.z()));
            int sea = 0, land = 0;
            for (int i = 0; i < 12; i++) {
                double angle = i * Math.PI / 6, reach = blob.radius() * 0.8, ground = ground(depth, blob.x() + (int) (Math.cos(angle) * reach), blob.z() + (int) (Math.sin(angle) * reach));
                sea += ground < SHORE - 4 ? 1 : 0;
                land += ground > 64 ? 1 : 0;
            }
            coast = warmth >= FROZEN && warmth < COLD && sea >= 3 && land >= 3;
            COASTS.put(blob.hash(), coast);
        }
        return coast;
    }

    private static double smooth(double t) {
        t = MathHelper.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
