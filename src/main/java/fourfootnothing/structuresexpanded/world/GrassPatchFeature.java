package fourfootnothing.structuresexpanded.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.block.ThickGrassBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.intprovider.ConstantIntProvider;
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.FeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;
import net.minecraft.world.gen.stateprovider.BlockStateProvider;

import java.util.Optional;

// A natural-looking grass (or fern, or flower) patch: blob shape with a ragged edge, (an optional core plant at the very middle,) dense tall plants fading out to sparse short ones,
// plus a few loose single plants scattered around it so the ground between patches isn't bare.
public class GrassPatchFeature extends Feature<GrassPatchFeature.Config> {

    // short_plant / tall_plant: what grows (tall gets both halves), radius: patch size, density: fill chance at the centre and edge,
    // tall_core: share of the radius that is mostly tall grass, tall_chance: how much of the core is tall.
    // scatter: loose single plants around the patch (scatter_short/tall_plant default to the patch's plants), scatter_tall_chance: share that are tall.
    // core_plant: an optional plant for the very middle (inside core_size of the radius), e.g. thick dry bushes in dry grass patches.
    // same_kind: share of the patch's short plants that are the kind short_plant gives at its centre (flower drifts of one species).
    // underwater: grows on the sea floor in still water instead of on land (seagrass).
    public record Config(BlockStateProvider shortPlant, BlockStateProvider tallPlant, IntProvider radius,
                         float centreDensity, float edgeDensity, float tallCore, float tallChance,
                         IntProvider scatter, Optional<BlockStateProvider> scatterShortPlant, Optional<BlockStateProvider> scatterTallPlant,
                         float scatterTallChance, Optional<BlockStateProvider> corePlant, float coreSize, float sameKind,
                         boolean underwater) implements FeatureConfig {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.TYPE_CODEC.fieldOf("short_plant").forGetter(Config::shortPlant),
                BlockStateProvider.TYPE_CODEC.fieldOf("tall_plant").forGetter(Config::tallPlant),
                IntProvider.createValidatingCodec(1, 16).fieldOf("radius").forGetter(Config::radius),
                Codec.floatRange(0, 1).fieldOf("centre_density").forGetter(Config::centreDensity),
                Codec.floatRange(0, 1).fieldOf("edge_density").forGetter(Config::edgeDensity),
                Codec.floatRange(0, 1).fieldOf("tall_core").forGetter(Config::tallCore),
                Codec.floatRange(0, 1).fieldOf("tall_chance").forGetter(Config::tallChance),
                IntProvider.createValidatingCodec(0, 32).optionalFieldOf("scatter", ConstantIntProvider.ZERO).forGetter(Config::scatter),
                BlockStateProvider.TYPE_CODEC.optionalFieldOf("scatter_short_plant").forGetter(Config::scatterShortPlant),
                BlockStateProvider.TYPE_CODEC.optionalFieldOf("scatter_tall_plant").forGetter(Config::scatterTallPlant),
                Codec.floatRange(0, 1).optionalFieldOf("scatter_tall_chance", 0.15F).forGetter(Config::scatterTallChance),
                BlockStateProvider.TYPE_CODEC.optionalFieldOf("core_plant").forGetter(Config::corePlant),
                Codec.floatRange(0, 1).optionalFieldOf("core_size", 0.3F).forGetter(Config::coreSize),
                Codec.floatRange(0, 1).optionalFieldOf("same_kind", 0.0F).forGetter(Config::sameKind),
                Codec.BOOL.optionalFieldOf("underwater", false).forGetter(Config::underwater)
        ).apply(instance, Config::new));
    }

    private static final double EDGE_WOBBLE = 0.25; // how ragged the outline is (share of the radius)
    private static final int SCATTER_REACH = 4;     // loose plants land up to radius + this many blocks out
    private static final int MAX_REACH = 16;        // a feature may only write this far from its origin

    public GrassPatchFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<Config> context) {
        StructureWorldAccess world = context.getWorld();
        Random random = context.getRandom();
        Config config = context.getConfig();
        BlockPos centre = context.getOrigin();
        int radius = config.radius().get(random);
        // Outline: radius varies smoothly with the angle (three random waves) so patches aren't circles.
        double a = random.nextDouble() * Math.PI * 2, b = random.nextDouble() * Math.PI * 2, c = random.nextDouble() * Math.PI * 2;
        BlockState kind = config.sameKind() > 0 ? config.shortPlant().get(random, centre) : null;
        Heightmap.Type ground = config.underwater() ? Heightmap.Type.OCEAN_FLOOR_WG : Heightmap.Type.WORLD_SURFACE_WG;
        int placed = 0;
        BlockPos.Mutable column = new BlockPos.Mutable();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double angle = Math.atan2(dz, dx);
                double wave = Math.sin(2 * angle + a) * 0.5 + Math.sin(3 * angle + b) * 0.3 + Math.sin(5 * angle + c) * 0.2;
                double edge = radius * (1 - EDGE_WOBBLE + EDGE_WOBBLE * wave);
                double d = Math.sqrt(dx * dx + dz * dz) / Math.max(edge, 0.5); // 0 = centre, 1 = edge
                if (d > 1 || random.nextFloat() > MathHelper.lerp((float) Math.pow(d, 1.5), config.centreDensity(), config.edgeDensity())) {
                    continue;
                }
                boolean core = config.corePlant().isPresent()
                        && random.nextFloat() < config.tallChance() * (1 - smoothstep(config.coreSize() * 0.5, config.coreSize() * 1.3, d));
                boolean tall = core || random.nextFloat() < config.tallChance() * (1 - smoothstep(config.tallCore() * 0.5, config.tallCore() * 1.3, d));
                BlockPos pos = world.getTopPosition(ground, column.set(centre.getX() + dx, 0, centre.getZ() + dz));
                BlockStateProvider plant = core ? config.corePlant().get() : tall ? config.tallPlant() : config.shortPlant();
                BlockState state = !tall && kind != null && random.nextFloat() < config.sameKind() ? kind : plant.get(random, pos);
                if (place(world, amount(state, d, random), pos, tall, config.underwater())) {
                    placed++;
                }
            }
        }
        // Loose single plants around the patch (short mostly, some tall).
        int scatter = config.scatter().get(random);
        int reach = Math.min(radius + SCATTER_REACH, MAX_REACH);
        for (int i = 0; i < scatter; i++) {
            BlockPos pos = world.getTopPosition(ground,
                    column.set(centre.getX() + random.nextBetween(-reach, reach), 0, centre.getZ() + random.nextBetween(-reach, reach)));
            boolean tall = random.nextFloat() < config.scatterTallChance();
            BlockStateProvider plant = tall ? config.scatterTallPlant().orElse(config.tallPlant()) : config.scatterShortPlant().orElse(config.shortPlant());
            if (place(world, amount(plant.get(random, pos), 1, random), pos, tall, config.underwater())) {
                placed++;
            }
        }
        return placed > 0;
    }

    // Tall plants may grow over short grass (where patches overlap the middle gets thicker). Two-high plants get both halves, thick grass its three parts
    // (also short_plant ones, e.g. tall grass among meadow flowers); single-block "tall" plants (tall dry grass) are placed as they are.
    // Underwater the same goes for still water and seagrass.
    private static boolean place(StructureWorldAccess world, BlockState state, BlockPos pos, boolean tall, boolean underwater) {
        BlockState here = world.getBlockState(pos);
        boolean free = underwater ? isWater(here) || tall && here.isOf(Blocks.SEAGRASS)
                : here.isAir() || tall && (here.isOf(Blocks.SHORT_GRASS) || here.isOf(Blocks.FERN) || here.isOf(Blocks.SHORT_DRY_GRASS));
        boolean thick = state.getBlock() instanceof ThickGrassBlock;
        boolean twoHigh = state.getBlock() instanceof TallPlantBlock;
        boolean roomAbove = underwater ? isWater(world.getBlockState(pos.up())) : world.isAir(pos.up()) && (!thick || world.isAir(pos.up(2)));
        if (!free || ((twoHigh || thick) && !roomAbove) || !state.canPlaceAt(world, pos)) {
            return false;
        }
        if (thick) {
            ThickGrassBlock.placeAt(world, pos, 2);
        } else if (twoHigh) {
            TallPlantBlock.placeAt(world, state, pos, 2);
        } else {
            world.setBlockState(pos, state, 2);
        }
        return true;
    }

    private static boolean isWater(BlockState state) {
        return state.isOf(Blocks.WATER) && state.getFluidState().isStill();
    }

    // Flower beds (pink petals, wildflowers) are thick in the middle and thin out to single flowers at the edge (d: 0 = centre, 1 = edge).
    private static BlockState amount(BlockState state, double d, Random random) {
        if (!state.contains(Properties.FLOWER_AMOUNT)) {
            return state;
        }
        return state.with(Properties.FLOWER_AMOUNT, MathHelper.clamp((int) Math.round(4 - 3 * d + random.nextFloat() - 0.5), 1, 4));
    }

    private static double smoothstep(double from, double to, double x) {
        double t = MathHelper.clamp((x - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
