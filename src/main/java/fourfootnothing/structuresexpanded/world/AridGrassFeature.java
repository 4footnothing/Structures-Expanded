package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.block.ThickGrassBlock;
import net.minecraft.block.Blocks;
import net.minecraft.block.TallPlantBlock;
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

// The arid grassland's cover (biome arid_grassland, ModBiomes): nearly every grass block of the biome gets tall grass, thick grass in
// big patches, thick dry grass in others (a slow noise picks which), short grass now and then; about 1 in 25 stays bare. Once a chunk,
// after the trees, for its own columns.
public class AridGrassFeature extends Feature<DefaultFeatureConfig> {

    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0xA21D6L));

    public AridGrassFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        Random random = context.getRandom();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        boolean changed = false;
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                int y = world.getTopY(Heightmap.Type.WORLD_SURFACE_WG, x, z);
                if (!world.getBlockState(pos.set(x, y - 1, z)).isOf(Blocks.GRASS_BLOCK) || !world.getBiome(pos).matchesKey(ModBiomes.ARID_GRASSLAND)) {
                    continue;
                }
                float roll = random.nextFloat();
                if (roll < 0.04F) {
                    continue; // bare
                }
                pos.setY(y);
                double kind = NOISE.sample(x / 22.0, z / 22.0);
                boolean room2 = world.isAir(pos.up()), room3 = room2 && world.isAir(pos.up(2));
                if (kind > 0.25 && room3 && roll < 0.85F) {
                    ThickGrassBlock.placeAt(world, pos, 2);
                } else if (kind < -0.35 && room2 && roll < 0.85F) {
                    TallPlantBlock.placeAt(world, ModBlocks.THICK_DRY_GRASS.getDefaultState(), pos, 2);
                } else if (room2 && roll < 0.88F) {
                    TallPlantBlock.placeAt(world, Blocks.TALL_GRASS.getDefaultState(), pos, 2);
                } else {
                    world.setBlockState(pos, Blocks.SHORT_GRASS.getDefaultState(), 2);
                }
                changed = true;
            }
        }
        return changed;
    }
}
