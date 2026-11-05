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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// A clump of 2-8 Spanish moss vines under a cave roof, hanging like a curtain: every ceiling spot around the middle is found first (fewer than 2:
// no clump), the vines take the spots nearest the middle (a ragged edge) and hang longest there, shorter towards the edge.
public class SpanishMossFeature extends Feature<DefaultFeatureConfig> {

    private static final int MIN_VINES = 2, MAX_VINES = 8, RADIUS = 3, MAX_LENGTH = 5;
    private static final int SCAN = 4; // the ceiling may be this far above or below the middle of the clump
    private static final float RAGGED = 1.5F; // random extra distance when picking spots, so the clump isn't a neat circle

    private record Spot(BlockPos top, double distance) {
    }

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
        List<Spot> spots = new ArrayList<>();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                BlockPos top = dx * dx + dz * dz <= RADIUS * RADIUS + 1 ? underCeiling(world, context.getOrigin().add(dx, 0, dz)) : null;
                if (top != null) {
                    spots.add(new Spot(top, Math.sqrt(dx * dx + dz * dz) + random.nextFloat() * RAGGED));
                }
            }
        }
        if (spots.size() < MIN_VINES) {
            return false;
        }
        spots.sort(Comparator.comparingDouble(Spot::distance));
        int vines = Math.min(spots.size(), MathHelper.nextBetween(random, MIN_VINES, MAX_VINES));
        for (Spot spot : spots.subList(0, vines)) {
            double edge = spot.distance() / (RADIUS + RAGGED);
            hang(world, spot.top(), MathHelper.clamp((int) Math.round((1 - edge) * MAX_LENGTH) + random.nextInt(3) - 1, 1, MAX_LENGTH));
        }
        return true;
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

    private static void hang(StructureWorldAccess world, BlockPos top, int wanted) {
        int length = 1;
        while (length < wanted && world.isAir(top.down(length))) {
            length++;
        }
        for (int i = 0; i < length - 1; i++) {
            world.setBlockState(top.down(i), ModBlocks.SPANISH_MOSS_PLANT.getDefaultState(), 2);
        }
        world.setBlockState(top.down(length - 1), ((AbstractPlantStemBlock) ModBlocks.SPANISH_MOSS).withMaxAge(ModBlocks.SPANISH_MOSS.getDefaultState()), 2); // full grown: only bone meal lengthens it
    }
}
