package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.dynamic.CodecHolder;
import net.minecraft.world.gen.densityfunction.DensityFunction;

// A world's terrain density with our mountains (Mountains) worked in: air under a mountain's height becomes solid (but for its caves).
// Put round the overworld's final density by NoiseConfigMixin, so heightmaps, structures and carvers all see them. A record: the chunk sampler caches by equals.
public record MountainDensity(DensityFunction inner, long seed, DensityFunction temperature, DensityFunction humidity, DensityFunction continents,
                              DensityFunction erosion) implements DensityFunction {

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
        if (density > 0 || y < Mountains.FLOOR || y > Mountains.MAX_TOP) {
            return density;
        }
        Mountains.Mountain mountain = at(pos.blockX(), pos.blockZ());
        double height = mountain == null ? 0 : mountain.height(pos.blockX(), pos.blockZ());
        return height > y && !mountain.cave(pos.blockX(), y, pos.blockZ(), height) ? Math.min(1, (height - y) / 8) : density;
    }

    public Mountains.Mountain at(int blockX, int blockZ) {
        return Mountains.at(seed, temperature, humidity, continents, erosion, blockX, blockZ);
    }

    @Override
    public DensityFunction apply(DensityFunctionVisitor visitor) {
        return visitor.apply(new MountainDensity(inner.apply(visitor), seed, temperature, humidity, continents, erosion));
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
