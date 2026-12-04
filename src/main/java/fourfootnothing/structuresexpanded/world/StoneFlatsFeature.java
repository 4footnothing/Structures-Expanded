package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

// The stony flats' ground (vanilla's surface gives a biome it doesn't know grass everywhere): before anything grows, each column of
// the biome gets stone (andesite in places) for its grass and dirt, gravel in big patches, and keeps its grass in others: few in the
// middle, more and more over the outer part (from 0.45 of the way out to the biome's edge at 0.8), so it fades into the land round it.
// The lava pools inside them get the same rock, without grass (LavaPoolsFeature digs the pools after).
public class StoneFlatsFeature extends Feature<DefaultFeatureConfig> {

    private static final int DEPTH = 5, GRAVEL_DEPTH = 2;
    private static final double FADE_START = 0.45, FADE = 0.35;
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
        MountainDensity density = world.toServerWorld().getChunkManager().getNoiseConfig().getNoiseRouter().finalDensity() instanceof MountainDensity d ? d : null;
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                int top = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z) - 1;
                RegistryEntry<Biome> biome = world.getBiome(pos.set(x, top, z));
                boolean lava = biome.matchesKey(ModBiomes.LAVA_POOLS);
                if (!lava && !biome.matchesKey(ModBiomes.STONE_FLATS)) {
                    continue;
                }
                Mountains.Mountain flats = density == null ? null : density.at(x, z);
                double fade = flats == null ? 1 : MathHelper.clamp((flats.rim(x, z) - FADE_START) / FADE, 0, 1); // 1 at the edge, 0 in the middle
                if (!lava && NOISE.sample(x / 24.0, z / 24.0) > 0.5 - 0.9 * fade) {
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
