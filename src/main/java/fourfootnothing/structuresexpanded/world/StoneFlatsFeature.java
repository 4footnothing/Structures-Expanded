package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

// The stone flats' ground (vanilla's surface gives a biome it doesn't know grass everywhere): before anything grows, each column of
// the biome gets stone (andesite in places) for its grass and dirt, gravel in big patches, and keeps its grass in others: few up on the
// flats, more and more down towards the biome's edge (y 90-100), so it fades into the land round it.
public class StoneFlatsFeature extends Feature<DefaultFeatureConfig> {

    private static final int DEPTH = 5, GRAVEL_DEPTH = 2, EDGE = 90, FADE = 10;
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0x570E1FL));

    public StoneFlatsFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        BlockPos.Mutable pos = new BlockPos.Mutable();
        boolean changed = false;
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                int top = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z) - 1;
                if (!world.getBiome(pos.set(x, top, z)).matchesKey(ModBiomes.STONE_FLATS)) {
                    continue;
                }
                double fade = MathHelper.clamp((EDGE + FADE - top) / (double) FADE, 0, 1); // 1 at the edge, 0 from 10 blocks up
                if (NOISE.sample(x / 24.0, z / 24.0) > 0.5 - 0.9 * fade) {
                    continue; // grass
                }
                boolean gravel = NOISE.sample(x / 18.0 + 71.3, z / 18.0) > 0.2;
                BlockState rock = (NOISE.sample(x / 11.0, z / 11.0 - 33.1) > 0.55 ? Blocks.ANDESITE : Blocks.STONE).getDefaultState();
                for (int y = top; y > top - DEPTH; y--) {
                    BlockState state = world.getBlockState(pos.setY(y));
                    if (state.isIn(BlockTags.DIRT) || gravel && y > top - GRAVEL_DEPTH && state.isIn(BlockTags.BASE_STONE_OVERWORLD)) {
                        world.setBlockState(pos, gravel && y > top - GRAVEL_DEPTH ? Blocks.GRAVEL.getDefaultState() : rock, 2);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }
}
