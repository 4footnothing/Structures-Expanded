package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.ArrayList;
import java.util.List;

// Lava pools (ModBiomes): hot springs on the stone flats. A cluster of 3-6 round pools of lava (1-3 deep over magma and blackstone), each
// ringed by orange terracotta, then yellow terracotta, then calcite with blackstone in patches, and calcite / blackstone splotches thinning
// out towards the biome's rim. One level for the whole cluster (the lowest ground at the pools' middles by the generator, so every chunk
// agrees), the ground round it eased to that. Raw generation after StoneFlatsFeature, once a chunk for its own columns (in the stone
// flats' chunks too, so a pool's rings never miss a chunk). The biome has no
// plants (its JSON), so nothing near the lava burns.
public class LavaPoolsFeature extends Feature<DefaultFeatureConfig> {

    private static final double ORANGE = 1.3, YELLOW = 1.65, CALCITE = 2.3, EASE = 1.7; // ring edges, in pool radii
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0x1A7A9L));

    public LavaPoolsFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        ModBiomes.Blob blob = ModBiomes.lavaPools(chunk.getCenterX(), chunk.getCenterZ(), // the 192-block cells line up with chunks
                world.toServerWorld().getChunkManager().getNoiseConfig().getMultiNoiseSampler());
        if (blob == null) {
            return false;
        }
        List<double[]> pools = pools(blob);
        int level = level(context.getGenerator(), world, pools);
        Random random = context.getRandom();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        boolean changed = false;
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                double s = nearest(pools, x, z);
                if (s >= CALCITE + EASE) {
                    continue;
                }
                changed = true;
                int natural = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z) - 1;
                if (s < 1) {
                    int depth = 1 + (int) Math.round(2 * Math.sqrt(1 - s));
                    cut(world, pos.set(x, 0, z), level, natural);
                    for (int y = Math.min(natural, level - depth); y <= level; y++) {
                        BlockState floor = (random.nextFloat() < 0.3F ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE).getDefaultState();
                        world.setBlockState(pos.setY(y), y > level - depth ? Blocks.LAVA.getDefaultState() : floor, 2);
                    }
                    continue;
                }
                boolean black = NOISE.sample(x / 5.0, z / 5.0) > 0.45;
                BlockState top = s < ORANGE ? Blocks.ORANGE_TERRACOTTA.getDefaultState() : s < YELLOW ? Blocks.YELLOW_TERRACOTTA.getDefaultState()
                        : s < CALCITE + 0.4 * NOISE.sample(x / 4.0 + 30, z / 4.0) || NOISE.sample(x / 3.0 - 30, z / 3.0) > 0.3 + 0.3 * (s - CALCITE) / EASE
                        ? (black ? Blocks.BLACKSTONE : Blocks.CALCITE).getDefaultState() : null;
                double eased = MathHelper.clamp((s - CALCITE) / EASE, 0, 1);
                int target = (int) Math.round(MathHelper.lerp(eased * eased * (3 - 2 * eased), level, natural));
                cut(world, pos.set(x, 0, z), target, natural);
                for (int y = natural + 1; y < target; y++) {
                    world.setBlockState(pos.setY(y), Blocks.STONE.getDefaultState(), 2);
                }
                if (top != null) {
                    for (int y = target; y > target - 2; y--) {
                        world.setBlockState(pos.setY(y), top, 2);
                    }
                } else if (target > natural) {
                    world.setBlockState(pos.setY(target), Blocks.STONE.getDefaultState(), 2);
                }
            }
        }
        return changed;
    }

    // 3-6 pools (x, z, radius) from the blob's hash, so every chunk agrees: a bigger one near the middle, the others spread round it
    // (all lava within 0.7 of the radius, so its chunks are the biome's or the flats', which run this too).
    private static List<double[]> pools(ModBiomes.Blob blob) {
        Random random = Random.create(blob.hash());
        List<double[]> pools = new ArrayList<>();
        int count = 3 + random.nextInt(4);
        for (int i = 0; i < count; i++) {
            double angle = (i + 0.6 * random.nextDouble()) * Math.PI * 2 / count, out = i == 0 ? 0.05 : 0.3 + 0.2 * random.nextDouble();
            double radius = blob.radius() * (i == 0 ? 0.16 + 0.04 * random.nextDouble() : 0.09 + 0.07 * random.nextDouble());
            pools.add(new double[]{blob.x() + Math.cos(angle) * out * blob.radius(), blob.z() + Math.sin(angle) * out * blob.radius(), Math.max(1.8, radius)});
        }
        return pools;
    }

    // Distance over the radius to the nearest pool (rims dented by noise): under 1 is lava.
    private static double nearest(List<double[]> pools, int x, int z) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < pools.size(); i++) {
            double[] pool = pools.get(i);
            double reach = pool[2] * (1 + 0.15 * NOISE.sample(x / 6.0 + i * 40, z / 6.0));
            best = Math.min(best, Math.hypot(x - pool[0], z - pool[1]) / reach);
        }
        return best;
    }

    // The lava's level: the lowest of the generator's ground heights at the pools' middles.
    private static int level(ChunkGenerator generator, StructureWorldAccess world, List<double[]> pools) {
        NoiseConfig noise = world.toServerWorld().getChunkManager().getNoiseConfig();
        int level = Integer.MAX_VALUE;
        for (double[] pool : pools) {
            level = Math.min(level, generator.getHeightOnGround((int) pool[0], (int) pool[1], Heightmap.Type.OCEAN_FLOOR_WG, world, noise) - 1);
        }
        return level;
    }

    // Takes the terrain, water and plants above the ground's new top away.
    private static void cut(StructureWorldAccess world, BlockPos.Mutable pos, int top, int natural) {
        for (int y = top + 1; y <= natural + 2; y++) {
            BlockState state = world.getBlockState(pos.setY(y));
            if (!state.isAir() && !state.isIn(BlockTags.LOGS)) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
            }
        }
    }
}
