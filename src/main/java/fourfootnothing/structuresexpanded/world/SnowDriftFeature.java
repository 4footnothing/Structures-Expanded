package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

// Vanilla's single snow layer rises into soft lumps on natural ground and sinks back down, up to MAX_LAYERS. Smooth noise, the same on both
// sides of a chunk line, so neighbouring columns stay close. Runs in every biome after vanilla's snow, so high snow in other biomes matches.
public class SnowDriftFeature extends Feature<DefaultFeatureConfig> {

    private static final int MAX_LAYERS = 4; // mobs still walk through 4
    private static final double LUMPS = 0.075, RIPPLES = 0.21;
    private static final double RISE = -0.05, PEAK = 0.6; // the noise where snow starts to rise and where it's at its deepest

    public SnowDriftFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        if (!world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_WORLDGEN)) {
            return false;
        }
        BlockPos origin = context.getOrigin();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        boolean changed = false;
        for (int x = origin.getX(); x < origin.getX() + 16; x++) {
            for (int z = origin.getZ(); z < origin.getZ() + 16; z++) {
                pos.set(x, world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1, z);
                BlockState state = world.getBlockState(pos);
                int layers = layers(x, z);
                if (layers > 1 && state.isOf(Blocks.SNOW) && state.get(SnowBlock.LAYERS) == 1 && isGround(world.getBlockState(pos.down()))) {
                    world.setBlockState(pos, state.with(SnowBlock.LAYERS, layers), 2);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static int layers(int x, int z) {
        double lump = Biome.FOLIAGE_NOISE.sample(x * LUMPS - 300, z * LUMPS - 300, false) * 0.9 + Biome.FOLIAGE_NOISE.sample(x * RIPPLES, z * RIPPLES - 300, false) * 0.1;
        return 1 + (int) Math.round(Math.clamp((lump - RISE) / (PEAK - RISE), 0, 1) * (MAX_LAYERS - 1));
    }

    // Not ice (frozen rivers stay in sight), leaves, roofs or floors.
    private static boolean isGround(BlockState state) {
        return state.isIn(BlockTags.DIRT) || state.isIn(BlockTags.BASE_STONE_OVERWORLD) || state.isIn(BlockTags.SAND) || state.isOf(Blocks.GRAVEL) || state.isOf(Blocks.SNOW_BLOCK);
    }
}
