package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.Arrays;

// The coloured badlands' ground (vanilla's badlands surface rules only know vanilla's badlands): before anything grows, the valley floor
// (under y 74, give or take, river and lake beds too) gets red sand over red sandstone, everything higher terracotta bands all the way down to y 63. The bands are
// laid out like vanilla's (SurfaceBuilder.createTerracottaBands, from the world's seed, wobbling with the same kind of offset noise) with
// orange closer together and more yellow, red and brown layers, fewer white ones.
public class BadlandsBandsFeature extends Feature<DefaultFeatureConfig> {

    private static final int LOWLAND = 74, BAND_BOTTOM = 63, SAND_DEPTH = 3, SANDSTONE_DEPTH = 3;
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0xBA4D5L));
    private static volatile Bands bands;

    private record Bands(long seed, BlockState[] states) {
    }

    public BadlandsBandsFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        BlockState[] layers = bands(world.getSeed());
        BlockPos.Mutable pos = new BlockPos.Mutable();
        boolean changed = false;
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                int top = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z) - 1;
                if (!world.getBiome(pos.set(x, top, z)).matchesKey(ModBiomes.COLOURED_BADLANDS)) {
                    continue;
                }
                boolean lowland = top < LOWLAND + 3 * NOISE.sample(x / 40.0, z / 40.0);
                int offset = (int) Math.round(4 * NOISE.sample(x / 256.0, z / 256.0 + 91.7));
                int bottom = lowland ? top - SAND_DEPTH - SANDSTONE_DEPTH : BAND_BOTTOM;
                for (int y = top; y > bottom; y--) {
                    BlockState state = world.getBlockState(pos.setY(y));
                    if (!state.isIn(BlockTags.BASE_STONE_OVERWORLD) && !state.isIn(BlockTags.DIRT) && !state.isIn(BlockTags.SAND) && !state.isOf(Blocks.GRAVEL)) {
                        continue; // water, ores, a cave's air
                    }
                    BlockState cover = lowland ? (y > top - SAND_DEPTH ? Blocks.RED_SAND : Blocks.RED_SANDSTONE).getDefaultState()
                            : layers[Math.floorMod(y + offset, layers.length)];
                    world.setBlockState(pos, cover, 2);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static BlockState[] bands(long seed) {
        Bands known = bands;
        if (known == null || known.seed() != seed) {
            known = new Bands(seed, layout(Random.create(seed ^ 0xC0105EDL)));
            bands = known;
        }
        return known.states();
    }

    // Vanilla's band layout with warmer numbers: orange every 1-4 (vanilla 1-5), 8-17 yellow / 7-16 brown / 9-18 red layers (vanilla 6-15
    // each), 6-11 white ones (vanilla 9-14).
    private static BlockState[] layout(Random random) {
        BlockState[] layers = new BlockState[192];
        Arrays.fill(layers, Blocks.TERRACOTTA.getDefaultState());
        for (int i = random.nextInt(4) + 1; i < layers.length; i += random.nextInt(4) + 1) {
            layers[i] = Blocks.ORANGE_TERRACOTTA.getDefaultState();
        }
        addLayers(random, layers, 1, 8, Blocks.YELLOW_TERRACOTTA);
        addLayers(random, layers, 2, 7, Blocks.BROWN_TERRACOTTA);
        addLayers(random, layers, 1, 9, Blocks.RED_TERRACOTTA);
        int whites = 6 + random.nextInt(6);
        for (int done = 0, at = 0; done < whites && at < layers.length; done++, at += random.nextInt(16) + 4) {
            layers[at] = Blocks.WHITE_TERRACOTTA.getDefaultState();
            if (at > 1 && random.nextBoolean()) {
                layers[at - 1] = Blocks.LIGHT_GRAY_TERRACOTTA.getDefaultState();
            }
            if (at < layers.length - 1 && random.nextBoolean()) {
                layers[at + 1] = Blocks.LIGHT_GRAY_TERRACOTTA.getDefaultState();
            }
        }
        return layers;
    }

    private static void addLayers(Random random, BlockState[] layers, int minHeight, int minCount, Block block) {
        for (int i = 0, count = minCount + random.nextInt(10); i < count; i++) {
            int height = minHeight + random.nextInt(3), start = random.nextInt(layers.length);
            for (int k = 0; k < height && start + k < layers.length; k++) {
                layers[start + k] = block.getDefaultState();
            }
        }
    }
}
