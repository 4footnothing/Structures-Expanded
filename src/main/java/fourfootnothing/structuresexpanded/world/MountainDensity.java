package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.dynamic.CodecHolder;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.gen.densityfunction.DensityFunction;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// A world's terrain density with our mountains (Mountains) worked in: air under a mountain's height becomes solid (but for its caves),
// and over the stony flats vanilla's land is blended towards their plains-like ground (flats()); the calcite cliffs raise theirs (CalciteCliffs).
// Put round the overworld's final density by NoiseConfigMixin, so heightmaps, structures and carvers all see them. A record: the chunk sampler caches by equals.
// estimate: the copy round the density vanilla guesses the surface from (aquifers, surface rules), which only needs the flats.
public record MountainDensity(DensityFunction inner, long seed, DensityFunction temperature, DensityFunction humidity, DensityFunction continents,
                              DensityFunction erosion, DensityFunction depth, DensityFunction ridges, boolean estimate) implements DensityFunction {

    // Vanilla gives the 20 blocks over its guessed surface local water tables walled in stone: guessed this far under the flats' top,
    // shaved-off hills are plain air (else they stand as stone shells full of water).
    private static final int ESTIMATE_DROP = 24;
    private static final double GROUND_SLOPE = 0.035; // vanilla's density gains ~0.035 a block downwards near the ground (median round a flats; 0.01-0.05)
    private static final int CAVE_ROOF = 4, CAVE_FADE = 12; // under the flats' ground the blend fades out between these depths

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
        if (y < Mountains.FLATS_FLOOR || y > Mountains.MAX_TOP) {
            return density;
        }
        Mountains.Mountain mountain = at(pos.blockX(), pos.blockZ());
        if (mountain != null && mountain.kind() == Mountains.Kind.STONE_FLATS) {
            if (mountain.flatness(pos.blockX(), pos.blockZ()) > 0) {
                return flats(density, pos, y, mountain);
            }
            mountain = null; // on vanilla's rivers and sea the flats leave its land alone (as a mountain they filled the sea up to their top)
        }
        if (estimate || density > 0) {
            return density;
        }
        double height = mountain == null || y < Mountains.FLOOR ? 0 : mountain.height(pos.blockX(), pos.blockZ());
        if (height > y) {
            return mountain.cave(pos.blockX(), y, pos.blockZ(), height) ? density : Math.min(1, (height - y) / 8);
        }
        double cliffs = CalciteCliffs.height(seed, temperature, depth, pos.blockX(), pos.blockZ(), () -> y + 128 * depth.sample(pos)); // vanilla's ground, as in flats(): only sampled near a cliff
        return cliffs > y ? Math.min(1, (cliffs - y) / 8) : density;
    }

    // The stony flats: vanilla's density blended towards a plain one round their ground (Mountain.flatness), so the land's height moves smoothly
    // from vanilla's to theirs, hills included. Under their ground (or vanilla's own guess of its ground, where lower: open air over low land is
    // filled up) the blend fades out, so vanilla's caves stay. The estimate copy blends to 24 under their ground.
    private double flats(double density, NoisePos pos, int y, Mountains.Mountain flats) {
        double share = flats.flatness(pos.blockX(), pos.blockZ());
        if (share <= 0) {
            return density;
        }
        int drop = estimate ? ESTIMATE_DROP : 0;
        double ground = flats.height(pos.blockX(), pos.blockZ()) - drop, below = ground - y;
        if (below > CAVE_ROOF) {
            double under = Math.min(ground, y + 128 * depth.sample(pos) - drop) - y; // vanilla's depth falls 1/128 a block, 0 about at its surface
            if (under > CAVE_ROOF) {
                double t = Math.min(1, (under - CAVE_ROOF) / CAVE_FADE);
                share *= 1 - t * t * (3 - 2 * t);
            }
        }
        return share <= 0 ? density : MathHelper.lerp(share, density, GROUND_SLOPE * below);
    }

    // The highest water table vanilla's aquifers may set at this aquifer point: the stony flats' top where they reshape the land, else no
    // limit. A block takes the table of its nearest point, up to an aquifer cell (16 blocks) away.
    public static int waterTop(int blockX, int blockZ) {
        MountainDensity density = of(ModBiomes.seed());
        Mountains.Mountain mountain = density == null ? null : density.at(blockX, blockZ);
        return mountain != null && mountain.shaves(blockX, blockZ, 16) ? mountain.top() : Integer.MAX_VALUE;
    }

    public Mountains.Mountain at(int blockX, int blockZ) {
        return Mountains.at(seed, temperature, humidity, continents, erosion, depth, ridges, blockX, blockZ);
    }

    @Override
    public DensityFunction apply(DensityFunctionVisitor visitor) {
        return visitor.apply(new MountainDensity(inner.apply(visitor), seed, temperature, humidity, continents, erosion, depth, ridges, estimate));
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
