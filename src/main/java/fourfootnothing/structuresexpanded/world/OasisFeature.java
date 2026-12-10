package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.block.LilyPadStemBlock;
import fourfootnothing.structuresexpanded.block.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FlowerbedBlock;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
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

// An oasis (ModBiomes): a flat pool with a ragged shore in the middle, sand beaches in places and grass to the water in others, patchy grass and
// moss that thins out into sand towards the rim, the ground eased from the pool's level back to the desert's, and desert sand under the biome's other
// columns (vanilla's surface gives a biome it doesn't know grass). Acacia trees round the pool, grass, ferns and moss carpets, sugar cane at the
// water, colonies of lily pads like the swamp's (bunches at their edges, a few flowers, stems). Raw generation, once a chunk for its own columns:
// everything comes from the oasis's position and the generator's heights, so the chunks agree. Terrain only is cut, so trees already grown stay.
public class OasisFeature extends Feature<DefaultFeatureConfig> {

    private static final double POOL = 0.42, MEADOW = 0.8; // parts of the radius
    private static final int SAND = 4, DEPTH = 8;
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0x0A515L));
    private static final Block[] FLOWERS = {ModBlocks.EICHHORNIA, ModBlocks.WATER_LILY, ModBlocks.RED_WATER_LILY};

    public OasisFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        ModBiomes.Blob oasis = ModBiomes.oasis(chunk.getCenterX(), chunk.getCenterZ(), // an oasis keeps 23 blocks off its cell's edges, chunks never cross one
                world.toServerWorld().getChunkManager().getNoiseConfig().getMultiNoiseSampler());
        Random random = context.getRandom();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int level = oasis == null ? 0 : level(context.getGenerator(), world, oasis);
        List<double[]> colonies = oasis == null ? List.of() : colonies(oasis);
        List<BlockPos> trees = new ArrayList<>();
        boolean changed = false;
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                int natural = world.getTopY(Heightmap.Type.WORLD_SURFACE_WG, x, z) - 1; // surface water counts as ground: the oasis fills it in
                double ratio = oasis == null ? Double.MAX_VALUE : oasis.ratio(x, z);
                if (ratio >= 1) {
                    if (world.getBiome(pos.set(x, natural, z)).matchesKey(ModBiomes.OASIS)) {
                        changed |= cover(world, pos, natural, natural, Blocks.SAND.getDefaultState(), Blocks.SAND.getDefaultState());
                    }
                    continue;
                }
                changed = true;
                double shape = shape(oasis, x, z);
                if (wet(oasis, x, z)) {
                    int depth = 1 + (int) Math.round(3 * Math.sqrt(Math.max(0, 1 - shape / POOL)));
                    cut(world, pos.set(x, 0, z), level, natural);
                    for (int y = Math.min(natural, level - depth); y <= level; y++) {
                        world.setBlockState(pos.setY(y), (y > level - depth ? Blocks.WATER : Blocks.SAND).getDefaultState(), 2);
                    }
                    ModFeatures.dropLoose(world, pos, level + 1, natural + 3);
                    if (world.isAir(pos.setY(level + 1))) {
                        lilyPad(world, pos, colonies, random);
                    }
                    continue;
                }
                double t = MathHelper.clamp((ratio - POOL) / (1 - POOL), 0, 1), eased = t * t * (3 - 2 * t);
                int target = (int) Math.round(MathHelper.lerp(eased, level, natural));
                boolean shore = besideWater(oasis, x, z);
                if (shore || shape < POOL + 0.1) {
                    target = Math.max(target, level); // holds the water in
                }
                cut(world, pos.set(x, 0, z), target, natural);
                double beach = POOL + 0.03 + 0.09 * NOISE.sample(x / 6.0 + 80, z / 6.0); // a few blocks of sand in places, grass to the water in others
                double fade = MathHelper.clamp((Math.max(shape, ratio) - MEADOW + 0.15) / 0.3, 0, 1); // grass gives way to sand: patchy, then scattered, then gone by the rim
                boolean grassy = shape >= beach && 0.75 * (0.5 + 0.5 * NOISE.sample(x / 3.0 + 20, z / 3.0 - 20)) + 0.25 * random.nextFloat() >= fade;
                boolean moss = grassy && NOISE.sample(x / 5.0 + 40, z / 5.0) > 0.35;
                BlockState top = (moss ? Blocks.MOSS_BLOCK : grassy ? Blocks.GRASS_BLOCK : Blocks.SAND).getDefaultState();
                cover(world, pos, target, natural, top, (grassy ? Blocks.DIRT : Blocks.SAND).getDefaultState());
                ModFeatures.dropLoose(world, pos.set(x, 0, z), target + 1, natural + 3);
                if (!world.isAir(pos.set(x, target + 1, z))) {
                    continue;
                }
                if (shore && target == level && random.nextFloat() < 0.3F) {
                    for (int cane = 1 + random.nextInt(3); cane > 0; cane--, pos.move(0, 1, 0)) {
                        world.setBlockState(pos, Blocks.SUGAR_CANE.getDefaultState(), 2);
                    }
                } else if (grassy && shape >= POOL + 0.1 && fade < 0.3 && Math.floorMod(x * 31 + z * 17 + oasis.hash(), 23) == 0) {
                    trees.add(new BlockPos(x, target + 1, z));
                } else if (moss) {
                    if (random.nextFloat() < 0.3F) {
                        world.setBlockState(pos, Blocks.MOSS_CARPET.getDefaultState(), 2);
                    }
                } else if (grassy) {
                    plant(world, pos, random.nextFloat());
                } else if (fade > 0 && random.nextFloat() < 0.05F) {
                    world.setBlockState(pos, (random.nextBoolean() ? Blocks.SHORT_DRY_GRASS : Blocks.DEAD_BUSH).getDefaultState(), 2);
                }
            }
        }
        if (!trees.isEmpty()) {
            var features = world.getRegistryManager().getOrThrow(RegistryKeys.CONFIGURED_FEATURE);
            for (BlockPos tree : trees) {
                features.getOptional(TreeConfiguredFeatures.ACACIA).ifPresent(feature -> feature.value().generate(world, context.getGenerator(), random, tree));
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

    // Takes the terrain and water above the ground's new top away (logs and anything not a full block stay: a neighbour's tree).
    private static void cut(StructureWorldAccess world, BlockPos.Mutable pos, int top, int natural) {
        for (int y = top + 1; y <= natural; y++) {
            if (terrain(world.getBlockState(pos.setY(y))) || !world.getFluidState(pos).isEmpty()) {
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
            if (y > natural ? state.isAir() || !state.getFluidState().isEmpty() : (terrain(state) || !state.getFluidState().isEmpty()) && !state.isOf(Blocks.BEDROCK)) {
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

    // Distance from the middle over the radius, stretched and dented by noise: the pool and its shore follow this, not the biome's lobed outline.
    private static double shape(ModBiomes.Blob oasis, int x, int z) {
        return Math.hypot(x - oasis.x(), z - oasis.z()) / oasis.radius() * (1 + 0.18 * NOISE.sample(x / 10.0 + 60, z / 10.0) + 0.07 * NOISE.sample(x / 4.0, z / 4.0 + 60));
    }

    // The pool's columns.
    public static boolean wet(ModBiomes.Blob oasis, int x, int z) {
        return shape(oasis, x, z) < POOL;
    }

    // A dry column next to the pool (whose water may still be to come in the next chunk).
    private static boolean besideWater(ModBiomes.Blob oasis, int x, int z) {
        return wet(oasis, x + 1, z) || wet(oasis, x - 1, z) || wet(oasis, x, z + 1) || wet(oasis, x, z - 1);
    }

    // 2-3 lily pad colonies (x, z, radius) somewhere in the pool, from the oasis's hash so every chunk agrees.
    private static List<double[]> colonies(ModBiomes.Blob oasis) {
        Random random = Random.create(oasis.hash());
        List<double[]> colonies = new ArrayList<>();
        for (int i = 2 + random.nextInt(2); i > 0; i--) {
            double angle = random.nextDouble() * Math.PI * 2, out = random.nextDouble() * POOL * 0.7 * oasis.radius();
            colonies.add(new double[]{oasis.x() + Math.cos(angle) * out, oasis.z() + Math.sin(angle) * out, 2 + random.nextDouble() * 2.5});
        }
        return colonies;
    }

    // LilyPadColonyFeature's look per column: packed in a colony's middle, thinner and lobed at its edge with bunches there; a few lily pad flowers.
    private static void lilyPad(StructureWorldAccess world, BlockPos.Mutable pos, List<double[]> colonies, Random random) {
        double out = Double.MAX_VALUE;
        for (int i = 0; i < colonies.size(); i++) {
            double[] colony = colonies.get(i);
            double edge = colony[2] * (0.8 + 0.45 * NOISE.sample(pos.getX() * 0.3 + i * 50, pos.getZ() * 0.3));
            out = Math.min(out, Math.hypot(pos.getX() - colony[0], pos.getZ() - colony[1]) / Math.max(edge, 1));
        }
        if (out > 1 || random.nextDouble() >= 0.97 - 0.55 * out * out) {
            return;
        }
        BlockState pad = random.nextDouble() < 1.55 * out * out * out * out ? ModBlocks.LILY_PAD_BUNCH.getDefaultState()
                .with(FlowerbedBlock.FLOWER_AMOUNT, 1 + random.nextInt(4)).with(FlowerbedBlock.HORIZONTAL_FACING, Direction.Type.HORIZONTAL.random(random))
                : random.nextFloat() < 0.1F ? FLOWERS[random.nextInt(FLOWERS.length)].getDefaultState() : Blocks.LILY_PAD.getDefaultState();
        world.setBlockState(pos, pad, 2);
        LilyPadStemBlock.grow(world, pos, random);
    }
}
