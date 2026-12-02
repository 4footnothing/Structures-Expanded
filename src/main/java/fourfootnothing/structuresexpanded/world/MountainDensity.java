package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.dynamic.CodecHolder;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.gen.densityfunction.DensityFunction;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// A world's terrain density with our mountains (Mountains) worked in: air under a mountain's height becomes solid (but for its caves),
// and land over the stone flats' top is shaved off.
// Put round the overworld's final density by NoiseConfigMixin, so heightmaps, structures and carvers all see them. A record: the chunk sampler caches by equals.
// estimate: the copy round the density vanilla guesses the surface from (aquifers, surface rules), which only needs the shaving.
public record MountainDensity(DensityFunction inner, long seed, DensityFunction temperature, DensityFunction humidity, DensityFunction continents,
                              DensityFunction erosion, DensityFunction ridges, boolean estimate) implements DensityFunction {

    // Vanilla gives the 20 blocks over its guessed surface local water tables walled in stone: guessed this far under the flats' top,
    // shaved-off hills are plain air (else they stand as stone shells full of water).
    private static final int ESTIMATE_DROP = 24;

    private static final Map<Long, MountainDensity> BY_SEED = new ConcurrentHashMap<>(); // the overworld's, for Creeks

    // The overworld terrain of this seed (null before its world loads), sampled outside a chunk: for the real ground where an estimate won't do.
    public static MountainDensity of(long seed) {
        return BY_SEED.get(seed);
    }

    public static MountainDensity remember(MountainDensity density) {
        BY_SEED.put(density.seed(), density);
        return density;
    }

    // The real ground's top in this column between y 40 and 90 (40 if none): the first solid block from above.
    public int ground(int blockX, int blockZ) {
        for (int y = 90; y > 40; y--) {
            if (sample(new UnblendedNoisePos(blockX, y, blockZ)) > 0) {
                return y;
            }
        }
        return 40;
    }

    @Override
    public double sample(NoisePos pos) {
        return shape(inner.sample(pos), pos);
    }

    @Override
    public void fill(double[] densities, EachApplier applier) {
        inner.fill(densities, applier);
        for (int i = 0; i < densities.length; i++) {
            densities[i] = shape(densities[i], applier.at(i));
        }
    }

    private double shape(double density, NoisePos pos) {
        int y = pos.blockY();
        if (estimate) {
            return y < Mountains.FLATS_LOWEST - ESTIMATE_DROP || y > Mountains.MAX_TOP ? density : shaved(density, pos, y);
        }
        if (y < Mountains.FLOOR || y > Mountains.MAX_TOP) {
            return density;
        }
        if (density > 0) {
            return y < Mountains.FLATS_LOWEST ? density : shaved(density, pos, y);
        }
        Mountains.Mountain mountain = at(pos.blockX(), pos.blockZ());
        double height = mountain == null ? 0 : mountain.height(pos.blockX(), pos.blockZ());
        return height > y && !mountain.cave(pos.blockX(), y, pos.blockZ(), height) ? Math.min(1, (height - y) / 8) : density;
    }

    // Solid ground over the stone flats' top, inside their rim, turns to air (part way where the shaving fades out).
    private double shaved(double density, NoisePos pos, int y) {
        Mountains.Mountain mountain = at(pos.blockX(), pos.blockZ());
        double shave = mountain == null ? 0 : mountain.shave(pos.blockX(), pos.blockZ());
        if (shave <= 0) {
            return density;
        }
        if (estimate) {
            double guess = mountain.height(pos.blockX(), pos.blockZ()) - ESTIMATE_DROP;
            return y > guess ? Math.min(density, (guess - y) / 8) : density; // all the way down, even where the shaving fades out
        }
        double height = mountain.height(pos.blockX(), pos.blockZ());
        return y > height ? MathHelper.lerp(shave, density, Math.min(density, (height - y) / 8)) : density;
    }

    public Mountains.Mountain at(int blockX, int blockZ) {
        return Mountains.at(seed, temperature, humidity, continents, erosion, ridges, blockX, blockZ);
    }

    @Override
    public DensityFunction apply(DensityFunctionVisitor visitor) {
        return visitor.apply(new MountainDensity(inner.apply(visitor), seed, temperature, humidity, continents, erosion, ridges, estimate));
    }

    @Override
    public double minValue() {
        return Math.min(-1, inner.minValue());
    }

    @Override
    public double maxValue() {
        return Math.max(1, inner.maxValue());
    }

    @Override
    public CodecHolder<? extends DensityFunction> getCodecHolder() {
        return inner.getCodecHolder(); // never saved: only the running world's router holds one
    }
}
