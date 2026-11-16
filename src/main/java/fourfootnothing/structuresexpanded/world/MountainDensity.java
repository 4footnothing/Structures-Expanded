package fourfootnothing.structuresexpanded.world;

import net.minecraft.util.dynamic.CodecHolder;
import net.minecraft.world.gen.densityfunction.DensityFunction;

// A world's final terrain density with our mountains (Mountains) on top: air under a mountain's height becomes solid. Put round the
// overworld's by NoiseConfigMixin, so heightmaps, structures and carvers all see the mountains. A record: the chunk sampler caches by equals.
public record MountainDensity(DensityFunction inner, long seed, DensityFunction temperature, DensityFunction humidity, DensityFunction continents) implements DensityFunction {

    @Override
    public double sample(NoisePos pos) {
        return raise(inner.sample(pos), pos);
    }

    @Override
    public void fill(double[] densities, EachApplier applier) {
        inner.fill(densities, applier);
        for (int i = 0; i < densities.length; i++) {
            densities[i] = raise(densities[i], applier.at(i));
        }
    }

    private double raise(double density, NoisePos pos) {
        int y = pos.blockY();
        if (density > 0 || y < Mountains.FLOOR || y > Mountains.MAX_TOP) {
            return density;
        }
        double height = Mountains.height(seed, temperature, humidity, continents, pos.blockX(), pos.blockZ());
        return height > y ? Math.min(1, (height - y) / 8) : density;
    }

    @Override
    public DensityFunction apply(DensityFunctionVisitor visitor) {
        return visitor.apply(new MountainDensity(inner.apply(visitor), seed, temperature, humidity, continents));
    }

    @Override
    public double minValue() {
        return inner.minValue();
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
