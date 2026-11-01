package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.block.SpanishMossBlock;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.AbstractPlantStemBlock;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

// A clump of 3-8 Spanish moss vines of different lengths around a spot under a ceiling (cave roofs, pale oak canopies).
public class SpanishMossFeature extends Feature<DefaultFeatureConfig> {

    private static final int MIN_VINES = 3, MAX_VINES = 8, RADIUS = 3, MAX_LENGTH = 5;
    private static final int SCAN = 4; // the ceiling may be this far above or below the middle of the clump

    public SpanishMossFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        Random random = context.getRandom();
        if (!world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_PLANTS)) {
            return false; // Custom Plants turned off for this world
        }
        int wanted = MathHelper.nextBetween(random, MIN_VINES, MAX_VINES), placed = 0;
        for (int attempt = 0; attempt < wanted * 4 && placed < wanted; attempt++) {
            BlockPos top = underCeiling(world, context.getOrigin().add(MathHelper.nextBetween(random, -RADIUS, RADIUS), 0, MathHelper.nextBetween(random, -RADIUS, RADIUS)));
            if (top != null) {
                hang(world, random, top);
                placed++;
            }
        }
        return placed > 0;
    }

    private static BlockPos underCeiling(StructureWorldAccess world, BlockPos column) {
        BlockState tip = ModBlocks.SPANISH_MOSS.getDefaultState();
        for (int y = SCAN; y >= -SCAN; y--) {
            BlockPos pos = column.up(y);
            // only straight under the ceiling, or a vine would grow on from the tip of another
            if (world.isAir(pos) && world.getBlockState(pos.up()).isIn(SpanishMossBlock.SUPPORTS) && tip.canPlaceAt(world, pos)) {
                return pos;
            }
        }
        return null;
    }

    private static void hang(StructureWorldAccess world, Random random, BlockPos top) {
        int wanted = 1 + random.nextInt(MAX_LENGTH), length = 1;
        while (length < wanted && world.isAir(top.down(length))) {
            length++;
        }
        for (int i = 0; i < length - 1; i++) {
            world.setBlockState(top.down(i), ModBlocks.SPANISH_MOSS_PLANT.getDefaultState(), 2);
        }
        world.setBlockState(top.down(length - 1), ((AbstractPlantStemBlock) ModBlocks.SPANISH_MOSS).withMaxAge(ModBlocks.SPANISH_MOSS.getDefaultState()), 2); // full grown: only bone meal lengthens it
    }
}
