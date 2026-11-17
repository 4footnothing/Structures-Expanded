package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.MultifaceBlock;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.ArrayList;
import java.util.List;

// Moss caves (ModBiomes): every stone, dirt or gravel face open to air or water in the biome turns to moss, with patches of tuff and mossy
// cobblestone; floors get moss carpets, grass, ferns, flowers and azaleas, walls and ceilings glow lichen. Underground decoration, once a
// chunk, over its 4x4x4 biome cells of ours (exact cells: the fuzzy lookup would cost a hash per block).
public class MossCaveFeature extends Feature<DefaultFeatureConfig> {

    private static final int BOTTOM = 8; // the biome's lowest block, over the deepslate
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0x6055CA7EL));
    private static final Block[] FLOWERS = {Blocks.DANDELION, Blocks.POPPY, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.ALLIUM, Blocks.BLUE_ORCHID};

    public MossCaveFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        BlockPos.Mutable pos = new BlockPos.Mutable();
        List<BlockPos> faces = new ArrayList<>();
        int bottom = Math.max(world.getBottomY(), BOTTOM) >> 2, top = world.getTopYInclusive() >> 2;
        for (int cellX = chunk.getStartX() >> 2; cellX <= chunk.getEndX() >> 2; cellX++) {
            for (int cellZ = chunk.getStartZ() >> 2; cellZ <= chunk.getEndZ() >> 2; cellZ++) {
                for (int cellY = bottom; cellY <= top; cellY++) {
                    if (!world.getBiomeForNoiseGen(cellX, cellY, cellZ).matchesKey(ModBiomes.MOSS_CAVES)) {
                        continue;
                    }
                    for (int x = cellX << 2; x < (cellX << 2) + 4; x++) {
                        for (int y = Math.max(cellY << 2, BOTTOM); y < (cellY << 2) + 4; y++) {
                            for (int z = cellZ << 2; z < (cellZ << 2) + 4; z++) {
                                if (covered(world.getBlockState(pos.set(x, y, z))) && open(world, pos)) {
                                    faces.add(pos.toImmutable());
                                }
                            }
                        }
                    }
                }
            }
        }
        Random random = context.getRandom();
        for (BlockPos face : faces) { // all turned first, so the plants find their ground
            double patch = NOISE.sample(face.getX() / 6.0, face.getY() / 6.0, face.getZ() / 6.0);
            world.setBlockState(face, (patch > 0.45 ? Blocks.TUFF : patch < -0.5 ? Blocks.MOSSY_COBBLESTONE : Blocks.MOSS_BLOCK).getDefaultState(), 2);
        }
        for (BlockPos face : faces) {
            decorate(world, face, random);
        }
        return !faces.isEmpty();
    }

    private static boolean covered(BlockState state) {
        return state.isOpaqueFullCube() && (state.isIn(BlockTags.BASE_STONE_OVERWORLD) || state.isIn(BlockTags.DIRT) || state.isOf(Blocks.GRAVEL));
    }

    private static boolean open(StructureWorldAccess world, BlockPos.Mutable pos) {
        for (Direction direction : Direction.values()) {
            BlockState state = world.getBlockState(pos.move(direction));
            pos.move(direction.getOpposite());
            if (state.isAir() || state.isOf(Blocks.WATER)) {
                return true;
            }
        }
        return false;
    }

    private static void decorate(StructureWorldAccess world, BlockPos face, Random random) {
        BlockPos above = face.up();
        if (world.isAir(above)) {
            float roll = random.nextFloat();
            boolean soil = world.getBlockState(face).isOf(Blocks.MOSS_BLOCK);
            if (roll < 0.3F) {
                world.setBlockState(above, Blocks.MOSS_CARPET.getDefaultState(), 2);
            } else if (soil && roll < 0.5F) {
                world.setBlockState(above, Blocks.SHORT_GRASS.getDefaultState(), 2);
            } else if (soil && roll < 0.56F) {
                world.setBlockState(above, Blocks.FERN.getDefaultState(), 2);
            } else if (soil && roll < 0.6F && world.isAir(above.up())) {
                TallPlantBlock.placeAt(world, Blocks.TALL_GRASS.getDefaultState(), above, 2);
            } else if (soil && roll < 0.66F) {
                world.setBlockState(above, FLOWERS[random.nextInt(FLOWERS.length)].getDefaultState(), 2);
            } else if (soil && roll < 0.68F) {
                world.setBlockState(above, (random.nextBoolean() ? Blocks.AZALEA : Blocks.FLOWERING_AZALEA).getDefaultState(), 2);
            }
        }
        for (Direction direction : Direction.values()) {
            if (direction == Direction.UP || random.nextFloat() >= (direction == Direction.DOWN ? 0.08F : 0.14F)) {
                continue;
            }
            BlockPos spot = face.offset(direction);
            BlockState state = world.getBlockState(spot);
            if (state.isAir() || state.isOf(Blocks.GLOW_LICHEN)) { // the lichen lies on the face touching this block
                world.setBlockState(spot, (state.isAir() ? Blocks.GLOW_LICHEN.getDefaultState() : state).with(MultifaceBlock.getProperty(direction.getOpposite()), true), 2);
            }
        }
    }
}
