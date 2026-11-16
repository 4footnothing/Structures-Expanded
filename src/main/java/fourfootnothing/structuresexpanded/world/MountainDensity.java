package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.Blocks;
import net.minecraft.util.dynamic.CodecHolder;
import net.minecraft.world.gen.chunk.AquiferSampler;
import net.minecraft.world.gen.densityfunction.DensityFunction;

// A world's terrain density with our landforms (Mountains) worked in: air under a mountain's height becomes solid (but for its caves),
// ground over a red desert basin's floor becomes air (and open water under its slopes ground). Put round the overworld's final density by NoiseConfigMixin, so heightmaps,
// structures and carvers all see them. estimate: the copy round the density vanilla guesses the surface from (aquifers, surface
// rules), which only needs the basins. A record: the chunk sampler caches by equals.
public record MountainDensity(DensityFunction inner, long seed, DensityFunction temperature, DensityFunction humidity, DensityFunction continents,
                              boolean estimate) implements DensityFunction {

    // Vanilla gives the 20 blocks over its guessed surface local water tables with stone walls between them: guessed this far under
    // a basin's floor, the open basin is all plain air.
    private static final int ESTIMATE_DROP = 24, BANK_FLOOR = 50;
    private static final AquiferSampler.FluidLevel DRY = new AquiferSampler.FluidLevel(Mountains.SEA, Blocks.AIR.getDefaultState());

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
        if (y < Mountains.BASIN_MIN || y > Mountains.MAX_TOP) {
            return density;
        }
        Mountains.Mountain mountain = at(pos.blockX(), pos.blockZ());
        if (mountain == null || !mountain.basin() && (estimate || density > 0 || y < Mountains.FLOOR)) {
            return density;
        }
        double height = mountain.height(pos.blockX(), pos.blockZ());
        if (height == 0) {
            return density;
        }
        if (mountain.basin()) {
            if (estimate) {
                height -= ESTIMATE_DROP;
            }
            if (y > height) {
                return Math.min(density, Math.max(-1, (height - y) / 8));
            }
            // its slopes are land up to 3 over sea level even where a sea or river lay: a bank that keeps the water out
            return !estimate && density <= 0 && y >= BANK_FLOOR && y < Mountains.SEA + 3 ? 0.5 : density;
        }
        return height > y && !mountain.cave(pos.blockX(), y, pos.blockZ(), height) ? Math.min(1, (height - y) / 8) : density;
    }

    public Mountains.Mountain at(int blockX, int blockZ) {
        return Mountains.at(seed, temperature, humidity, continents, blockX, blockZ);
    }

    // The sea stays out of the basins: the part of one under sea level is air, not water. Dry out to the rim: vanilla asks for the level
    // at a point up to a chunk off the block it fills, and the slopes' open water is banked up anyway.
    public AquiferSampler.FluidLevelSampler dry(AquiferSampler.FluidLevelSampler levels) {
        return (x, y, z) -> {
            Mountains.Mountain mountain = y < Mountains.BASIN_MIN ? null : at(x, z);
            return mountain != null && mountain.basin() && mountain.height(x, z) != 0 ? DRY : levels.getFluidLevel(x, y, z);
        };
    }

    @Override
    public DensityFunction apply(DensityFunctionVisitor visitor) {
        return visitor.apply(new MountainDensity(inner.apply(visitor), seed, temperature, humidity, continents, estimate));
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
