package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

// Desert caves / red desert caves (ModBiomes): the rock of the biome's 4x4x4 cells, and in noise patches up to 2 blocks past their sides
// (exact cells would leave straight seams; the fuzzy lookup would cost a hash per block), turns to sandstone or red sandstone, dirt and gravel to sand; floors get sand in patches and a dead bush now and then. Ores
// stay. Underground decoration, once a chunk, y -16 and up: from y 8 down to -16 fewer and fewer blocks turn (like vanilla's stone to
// deepslate), so the caves fade out.
public class DesertCaveFeature extends Feature<DefaultFeatureConfig> {

    private static final int MARGIN = 2; // how far past a cell's sides the rock may turn, in noise patches
    private static final int FADE_TOP = 8, BOTTOM = -16; // every block turns above FADE_TOP, none under BOTTOM
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0xDE5E27CAL));
    private final RegistryKey<Biome> biome;
    private final BlockState stone, sand;

    public DesertCaveFeature(RegistryKey<Biome> biome, Block stone, Block sand) {
        super(DefaultFeatureConfig.CODEC);
        this.biome = biome;
        this.stone = stone.getDefaultState();
        this.sand = sand.getDefaultState();
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        Random random = context.getRandom();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE; // the block heights of the cells turned
        int bottom = Math.max(world.getBottomY(), BOTTOM) >> 2, top = world.getTopYInclusive() >> 2;
        int minX = chunk.getStartX(), maxX = chunk.getEndX(), minZ = chunk.getStartZ(), maxZ = chunk.getEndZ();
        for (int cellX = minX - MARGIN >> 2; cellX <= maxX + MARGIN >> 2; cellX++) { // the cells just past the chunk's sides reach in too
            for (int cellZ = minZ - MARGIN >> 2; cellZ <= maxZ + MARGIN >> 2; cellZ++) {
                for (int cellY = bottom; cellY <= top; cellY++) {
                    if (!world.getBiomeForNoiseGen(cellX, cellY, cellZ).matchesKey(biome)) {
                        continue;
                    }
                    int cx = cellX << 2, cy = cellY << 2, cz = cellZ << 2;
                    low = Math.min(low, Math.max(cy - MARGIN, BOTTOM));
                    high = Math.max(high, cy + 3 + MARGIN);
                    for (int x = Math.max(cx - MARGIN, minX); x <= Math.min(cx + 3 + MARGIN, maxX); x++) {
                        for (int y = Math.max(cy - MARGIN, BOTTOM); y <= cy + 3 + MARGIN; y++) {
                            for (int z = Math.max(cz - MARGIN, minZ); z <= Math.min(cz + 3 + MARGIN, maxZ); z++) {
                                int out = Math.max(outside(x, cx), Math.max(outside(y, cy), outside(z, cz)));
                                if (out > 0 && NOISE.sample(x / 3.0, y / 3.0, z / 3.0) < 0.5 * out - 0.25) {
                                    continue; // a ragged edge, not the cell's straight side
                                }
                                if (y < FADE_TOP && Math.floorMod(MathHelper.hashCode(x, y, z), 1024) >= 1024 * (y - BOTTOM) / (FADE_TOP - BOTTOM)) {
                                    continue; // fading out downwards
                                }
                                BlockState state = world.getBlockState(pos.set(x, y, z));
                                if (state.isIn(BlockTags.BASE_STONE_OVERWORLD)) {
                                    world.setBlockState(pos, stone, 2);
                                } else if (state.isIn(BlockTags.DIRT) || state.isOf(Blocks.GRAVEL)) {
                                    world.setBlockState(pos, sand, 2);
                                }
                            }
                        }
                    }
                }
            }
        }
        if (low > high) {
            return false;
        }
        // floors, once all the rock has turned: sand on solid ground, dead bushes on some of it
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                for (int y = Math.max(low, BOTTOM + 1); y <= high; y++) {
                    if (world.getBlockState(pos.set(x, y, z)) == stone && world.isAir(pos.move(0, 1, 0)) && !world.isAir(pos.move(0, -2, 0))
                            && NOISE.sample(x / 6.0, y / 6.0, z / 6.0) > -0.1) {
                        world.setBlockState(pos.set(x, y, z), sand, 2);
                        if (random.nextFloat() < 0.03F) {
                            world.setBlockState(pos.set(x, y + 1, z), Blocks.DEAD_BUSH.getDefaultState(), 2);
                        }
                    }
                }
            }
        }
        return true;
    }

    // How far v lies outside the cell starting at start (0: inside).
    private static int outside(int v, int start) {
        return v < start ? start - v : Math.max(0, v - start - 3);
    }
}
