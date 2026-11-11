package fourfootnothing.structuresexpanded.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.block.LilyPadStemBlock;
import fourfootnothing.structuresexpanded.block.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.FlowerbedBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.FeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

// One colony of lily pads, grown outward across the water from a single spot: packed in the middle, thinner and lobed at the edge,
// and it can't jump over land. The radius decides whether it's a little bunch or a big raft.
public class LilyPadColonyFeature extends Feature<LilyPadColonyFeature.Config> {

    public record Config(IntProvider radius) implements FeatureConfig {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                IntProvider.createValidatingCodec(1, 9).fieldOf("radius").forGetter(Config::radius)
        ).apply(instance, Config::new));
    }

    private static final int START_TRIES = 8, START_RADIUS = 4;
    private static final double LOBES = 0.45, LOBE_SCALE = 0.3; // how far the edge wanders, and how tight its bends are
    private static final double PACKED = 0.97, THINNED = 0.55;  // chance of a pad at the middle, and how much of it is lost by the edge
    private static final double BUNCH_EDGE = 1.55;              // bunches hug the edge (chance grows with out^4, sure at the rim): about 1 pad in 3 overall

    public LilyPadColonyFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<Config> context) {
        StructureWorldAccess world = context.getWorld();
        Random random = context.getRandom();
        BlockPos start = findWater(world, random, context.getOrigin());
        if (start == null) {
            return false;
        }
        int radius = context.getConfig().radius().get(random);
        double noiseX = random.nextDouble() * 4096, noiseZ = random.nextDouble() * 4096; // every colony its own outline
        Set<BlockPos> seen = new HashSet<>(Set.of(start));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(seen);
        while (!open.isEmpty()) {
            BlockPos pos = open.poll();
            double edge = radius * (0.8 + LOBES * Biome.FOLIAGE_NOISE.sample(pos.getX() * LOBE_SCALE + noiseX, pos.getZ() * LOBE_SCALE + noiseZ, false));
            double out = Math.hypot(pos.getX() - start.getX(), pos.getZ() - start.getZ()) / Math.max(edge, 1);
            if (out > 1) {
                continue;
            }
            if (random.nextDouble() < PACKED - THINNED * out * out) {
                world.setBlockState(pos.up(), random.nextDouble() < BUNCH_EDGE * out * out * out * out ? ModBlocks.LILY_PAD_BUNCH.getDefaultState()
                        .with(FlowerbedBlock.FLOWER_AMOUNT, 1 + random.nextInt(4)).with(FlowerbedBlock.HORIZONTAL_FACING, Direction.Type.HORIZONTAL.random(random))
                        : Blocks.LILY_PAD.getDefaultState(), Block.NOTIFY_LISTENERS);
                LilyPadStemBlock.grow(world, pos.up(), random);
            }
            for (Direction direction : Direction.Type.HORIZONTAL) {
                BlockPos next = pos.offset(direction);
                if (isOpenWater(world, next) && seen.add(next)) {
                    open.add(next);
                }
            }
        }
        return true;
    }

    private static BlockPos findWater(StructureWorldAccess world, Random random, BlockPos origin) {
        for (int i = 0; i < START_TRIES; i++) {
            BlockPos spot = world.getTopPosition(Heightmap.Type.WORLD_SURFACE_WG, origin.add(random.nextInt(START_RADIUS * 2 + 1) - START_RADIUS, 0,
                    random.nextInt(START_RADIUS * 2 + 1) - START_RADIUS)).down();
            if (isOpenWater(world, spot)) {
                return spot;
            }
        }
        return null;
    }

    private static boolean isOpenWater(StructureWorldAccess world, BlockPos pos) {
        return world.getBlockState(pos).isOf(Blocks.WATER) && world.getFluidState(pos).isStill() && world.isAir(pos.up());
    }
}
