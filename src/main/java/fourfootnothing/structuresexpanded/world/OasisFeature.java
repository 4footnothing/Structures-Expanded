package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.registry.RegistryKeys;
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
import net.minecraft.world.gen.feature.TreeConfiguredFeatures;
import net.minecraft.world.gen.feature.util.FeatureContext;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.ArrayList;
import java.util.List;

// An oasis (ModBiomes): a flat pool in the middle, a sand beach, patchy grass and moss, the ground eased from the pool's level back to the
// desert's out to the rim, and desert sand under the biome's other columns (vanilla's surface gives a biome it doesn't know grass). Jungle trees and
// bushes round the pool, grass, ferns and moss carpets, sugar cane at the water, lily pads on it. Raw generation, once a chunk for its own columns:
// everything comes from the oasis's position and the generator's heights, so the chunks agree. Terrain only is cut, so trees already grown stay.
public class OasisFeature extends Feature<DefaultFeatureConfig> {

    private static final double POOL = 0.42, BEACH = 0.5, MEADOW = 0.8; // parts of the radius
    private static final int SAND = 4, DEPTH = 8;
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0x0A515L));

    public OasisFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        ModBiomes.Blob oasis = ModBiomes.oasis(chunk.getCenterX(), chunk.getCenterZ()); // an oasis keeps 23 blocks off its cell's edges, chunks never cross one
        Random random = context.getRandom();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int level = oasis == null ? 0 : level(context.getGenerator(), world, oasis);
        List<BlockPos> trees = new ArrayList<>();
        boolean changed = false;
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                int natural = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z) - 1;
                double ratio = oasis == null ? Double.MAX_VALUE : oasis.ratio(x, z);
                if (ratio >= 1) {
                    if (world.getBiome(pos.set(x, natural, z)).matchesKey(ModBiomes.OASIS)) {
                        changed |= cover(world, pos, natural, natural, Blocks.SAND.getDefaultState(), Blocks.SAND.getDefaultState());
                    }
                    continue;
                }
                changed = true;
                if (ratio < POOL) {
                    int depth = 1 + (int) Math.round(3 * Math.sqrt(1 - ratio / POOL));
                    cut(world, pos.set(x, 0, z), level, natural);
                    for (int y = Math.min(natural, level - depth); y <= level; y++) {
                        world.setBlockState(pos.setY(y), (y > level - depth ? Blocks.WATER : Blocks.SAND).getDefaultState(), 2);
                    }
                    if (random.nextFloat() < 0.12F && world.isAir(pos.setY(level + 1))) {
                        world.setBlockState(pos, Blocks.LILY_PAD.getDefaultState(), 2);
                    }
                    continue;
                }
                double t = (ratio - POOL) / (1 - POOL), eased = t * t * (3 - 2 * t);
                int target = (int) Math.round(MathHelper.lerp(eased, level, natural));
                if (ratio < BEACH) {
                    target = Math.max(target, level); // holds the water in
                }
                cut(world, pos.set(x, 0, z), target, natural);
                double edge = NOISE.sample(x / 7.0, z / 7.0);
                boolean grassy = ratio >= BEACH + 0.05 * edge && ratio < MEADOW + 0.12 * edge;
                boolean moss = grassy && NOISE.sample(x / 5.0 + 40, z / 5.0) > 0.35;
                BlockState top = (moss ? Blocks.MOSS_BLOCK : grassy ? Blocks.GRASS_BLOCK : Blocks.SAND).getDefaultState();
                cover(world, pos, target, natural, top, (grassy ? Blocks.DIRT : Blocks.SAND).getDefaultState());
                if (!world.isAir(pos.set(x, target + 1, z))) {
                    continue;
                }
                if (grassy && ratio < MEADOW - 0.05 && Math.floorMod(x * 31 + z * 17 + oasis.hash(), 19) == 0) {
                    trees.add(new BlockPos(x, target + 1, z));
                } else if (moss) {
                    if (random.nextFloat() < 0.3F) {
                        world.setBlockState(pos, Blocks.MOSS_CARPET.getDefaultState(), 2);
                    }
                } else if (grassy) {
                    plant(world, pos, random.nextFloat());
                } else if (target == level && random.nextFloat() < 0.3F && besideWater(oasis, x, z)) {
                    for (int cane = 1 + random.nextInt(3); cane > 0; cane--, pos.move(0, 1, 0)) {
                        world.setBlockState(pos, Blocks.SUGAR_CANE.getDefaultState(), 2);
                    }
                }
            }
        }
        if (!trees.isEmpty()) {
            var features = world.getRegistryManager().getOrThrow(RegistryKeys.CONFIGURED_FEATURE);
            for (BlockPos tree : trees) {
                features.getOptional(random.nextFloat() < 0.65F ? TreeConfiguredFeatures.JUNGLE_TREE_NO_VINE : TreeConfiguredFeatures.JUNGLE_BUSH)
                        .ifPresent(feature -> feature.value().generate(world, context.getGenerator(), random, tree));
            }
        }
        return changed;
    }

    // The water's level (and the ground's round it): the lowest of the generator's ground heights at the middle and four points half way out.
    private static int level(ChunkGenerator generator, StructureWorldAccess world, ModBiomes.Blob oasis) {
        NoiseConfig noise = world.toServerWorld().getChunkManager().getNoiseConfig();
        int half = oasis.radius() / 2, level = Integer.MAX_VALUE;
        for (int[] spot : new int[][]{{0, 0}, {half, 0}, {-half, 0}, {0, half}, {0, -half}}) {
            level = Math.min(level, generator.getHeightOnGround(oasis.x() + spot[0], oasis.z() + spot[1], Heightmap.Type.OCEAN_FLOOR_WG, world, noise) - 1);
        }
        return level;
    }

    // Takes the terrain above the ground's new top away (logs and anything not a full block stay: a neighbour's tree).
    private static void cut(StructureWorldAccess world, BlockPos.Mutable pos, int top, int natural) {
        for (int y = top + 1; y <= natural; y++) {
            if (terrain(world.getBlockState(pos.setY(y)))) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
            }
        }
    }

    // The column's top block, SAND - 1 blocks of under, then sandstone, DEPTH deep or down to the natural ground where it was raised.
    private static boolean cover(StructureWorldAccess world, BlockPos.Mutable pos, int top, int natural, BlockState surface, BlockState under) {
        boolean changed = false;
        for (int y = top; y > top - DEPTH || y > natural; y--) {
            int depth = top - y;
            BlockState state = world.getBlockState(pos.setY(y));
            if (y > natural ? state.isAir() || !state.getFluidState().isEmpty() : terrain(state) && !state.isOf(Blocks.BEDROCK)) {
                world.setBlockState(pos, depth == 0 ? surface : depth < SAND ? under : Blocks.SANDSTONE.getDefaultState(), 2);
                changed = true;
            }
        }
        return changed;
    }

    private static boolean terrain(BlockState state) {
        return state.isOpaqueFullCube() && !state.isIn(BlockTags.LOGS);
    }

    private static void plant(StructureWorldAccess world, BlockPos.Mutable pos, float roll) {
        if (roll < 0.04F && world.isAir(pos.up())) {
            TallPlantBlock.placeAt(world, Blocks.TALL_GRASS.getDefaultState(), pos, 2);
        } else if (roll < 0.4F) {
            world.setBlockState(pos, Blocks.SHORT_GRASS.getDefaultState(), 2);
        } else if (roll < 0.48F) {
            world.setBlockState(pos, Blocks.FERN.getDefaultState(), 2);
        }
    }

    // A beach column next to the pool (whose water may still be to come in the next chunk).
    private static boolean besideWater(ModBiomes.Blob oasis, int x, int z) {
        return oasis.ratio(x + 1, z) < POOL || oasis.ratio(x - 1, z) < POOL || oasis.ratio(x, z + 1) < POOL || oasis.ratio(x, z - 1) < POOL;
    }
}
