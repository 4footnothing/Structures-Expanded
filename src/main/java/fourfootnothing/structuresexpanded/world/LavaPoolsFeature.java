package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.ArrayList;
import java.util.List;

// Lava pools (ModBiomes): hot springs in clusters on the stony flats. Each is 2-4 round pools of lava (1-3 deep over magma and blackstone)
// at one level (the lowest ground at the pools' middles by the generator, so every chunk agrees), ringed by even bands a set number of
// blocks wide: orange terracotta, yellow terracotta, calcite, diorite, with spots of blackstone past the orange; past them the ground
// eases back to its own height. Steam:
// mixin/client/LavaFluidMixin. Raw generation after StoneFlatsFeature, once a chunk for its own columns, from its own and the neighbouring
// cells' springs (the rings reach past a cell); it runs in the stony flats' chunks too. The biome has no plants (its JSON), and the
// flats' grass stays outside the rings, so nothing near the lava burns.
public class LavaPoolsFeature extends Feature<DefaultFeatureConfig> {

    private static final double ORANGE = 1.5, YELLOW = 3, CALCITE = 5, DIORITE = 7, EASE = 11; // band edges, blocks past the lava
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0x1A7A9L));

    private record Spring(List<double[]> pools, int level) {}

    public LavaPoolsFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        List<Spring> springs = springs(context.getGenerator(), world, chunk);
        if (springs.isEmpty()) {
            return false;
        }
        Random random = context.getRandom();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        boolean changed = false;
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                Spring spring = null;
                double past = EASE, depthShare = 0; // blocks past the nearest lava's edge (negative inside), how far in over that pool's radius
                for (Spring s : springs) {
                    for (int i = 0; i < s.pools().size(); i++) {
                        double[] pool = s.pools().get(i);
                        double reach = pool[2] * (1 + 0.12 * NOISE.sample(x / 7.0 + i * 40, z / 7.0)), distance = Math.hypot(x - pool[0], z - pool[1]);
                        if (distance - reach < past) {
                            past = distance - reach;
                            depthShare = 1 - distance / reach;
                            spring = s;
                        }
                    }
                }
                if (spring == null) {
                    continue;
                }
                changed = true;
                int level = spring.level(), natural = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z) - 1;
                if (past < 0) {
                    int depth = 1 + (int) Math.round(2 * Math.sqrt(depthShare));
                    cut(world, pos.set(x, 0, z), level, natural);
                    for (int y = Math.min(natural, level - depth); y <= level; y++) {
                        BlockState floor = (random.nextFloat() < 0.3F ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE).getDefaultState();
                        world.setBlockState(pos.setY(y), y > level - depth ? Blocks.LAVA.getDefaultState() : floor, 2);
                    }
                    ModFeatures.dropLoose(world, pos, level + 1, natural + 4);
                    continue;
                }
                boolean spot = past >= ORANGE && past < DIORITE && NOISE.sample(x / 3.5 + 90, z / 3.5) > 0.55; // blackstone in spots
                BlockState band = (past < ORANGE ? Blocks.ORANGE_TERRACOTTA : spot ? Blocks.BLACKSTONE : past < YELLOW ? Blocks.YELLOW_TERRACOTTA
                        : past < CALCITE ? Blocks.CALCITE : past < DIORITE ? Blocks.DIORITE : Blocks.AIR).getDefaultState();
                double eased = MathHelper.clamp((past - DIORITE) / (EASE - DIORITE), 0, 1);
                int target = (int) Math.round(MathHelper.lerp(eased * eased * (3 - 2 * eased), level, natural));
                cut(world, pos.set(x, 0, z), target, natural);
                for (int y = natural + 1; y < target; y++) {
                    world.setBlockState(pos.setY(y), Blocks.STONE.getDefaultState(), 2);
                }
                if (!band.isAir()) {
                    for (int y = target; y > target - 2; y--) {
                        world.setBlockState(pos.setY(y), band, 2);
                    }
                } else if (target > natural) {
                    world.setBlockState(pos.setY(target), Blocks.STONE.getDefaultState(), 2);
                }
                ModFeatures.dropLoose(world, pos, target + 1, natural + 4);
            }
        }
        return changed;
    }

    // A column in one of the springs' lava (Hot Hot Hot Springs: dying in a real spring, not in lava a player poured).
    public static boolean inPool(ServerWorld world, int x, int z) {
        MultiNoiseUtil.MultiNoiseSampler sampler = world.getChunkManager().getNoiseConfig().getMultiNoiseSampler();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                ModBiomes.Blob blob = ModBiomes.lavaPools(x + dx * ModBiomes.LAVA_CELL, z + dz * ModBiomes.LAVA_CELL, sampler);
                List<double[]> pools = blob == null ? List.of() : pools(blob);
                for (int i = 0; i < pools.size(); i++) {
                    double[] pool = pools.get(i);
                    if (Math.hypot(x - pool[0], z - pool[1]) < pool[2] * (1 + 0.12 * NOISE.sample(x / 7.0 + i * 40, z / 7.0))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // The springs of this chunk's 64-block cell and the cells round it (they line up with chunks) that reach into the chunk.
    private static List<Spring> springs(ChunkGenerator generator, StructureWorldAccess world, ChunkPos chunk) {
        MultiNoiseUtil.MultiNoiseSampler sampler = world.toServerWorld().getChunkManager().getNoiseConfig().getMultiNoiseSampler();
        List<Spring> springs = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                ModBiomes.Blob blob = ModBiomes.lavaPools(chunk.getCenterX() + dx * ModBiomes.LAVA_CELL, chunk.getCenterZ() + dz * ModBiomes.LAVA_CELL, sampler);
                if (blob == null) {
                    continue;
                }
                List<double[]> pools = pools(blob);
                int reach = 0;
                for (double[] pool : pools) {
                    reach = Math.max(reach, (int) Math.ceil(Math.hypot(pool[0] - blob.x(), pool[1] - blob.z()) + pool[2] * 1.12 + EASE));
                }
                if (blob.x() + reach >= chunk.getStartX() && blob.x() - reach <= chunk.getEndX() && blob.z() + reach >= chunk.getStartZ() && blob.z() - reach <= chunk.getEndZ()) {
                    springs.add(new Spring(pools, level(generator, world, pools)));
                }
            }
        }
        return springs;
    }

    // 2-4 pools (x, z, radius) from the blob's hash, so every chunk agrees: one in the middle, the others beside it, all within 0.85 of the
    // biome's radius (the bands round them fill the rest; all lava within its cell).
    private static List<double[]> pools(ModBiomes.Blob blob) {
        Random random = Random.create(blob.hash());
        double scale = blob.radius() * 0.85;
        List<double[]> pools = new ArrayList<>();
        int count = 2 + random.nextInt(3);
        double start = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            double angle = start + i * Math.PI * 2 / Math.max(1, count - 1) + 0.5 * random.nextDouble(), out = i == 0 ? 0 : 0.45 + 0.2 * random.nextDouble();
            double radius = scale * (i == 0 ? 0.28 + 0.07 * random.nextDouble() : 0.15 + 0.08 * random.nextDouble());
            pools.add(new double[]{blob.x() + Math.cos(angle) * out * scale, blob.z() + Math.sin(angle) * out * scale, Math.max(1.8, radius)});
        }
        return pools;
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
