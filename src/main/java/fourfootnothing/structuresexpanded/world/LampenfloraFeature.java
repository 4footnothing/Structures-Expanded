package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.MultifaceBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

// A patch of 4-12 lampenflora faces on the cave floor and walls around a spot (ceilings stay bare).
public class LampenfloraFeature extends Feature<DefaultFeatureConfig> {

    private static final int MIN = 4, MAX = 12, RADIUS = 2;
    private static final Direction[] FACES = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    public LampenfloraFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        Random random = context.getRandom();
        if (!world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_PLANTS)) {
            return false;
        }
        int wanted = MathHelper.nextBetween(random, MIN, MAX), placed = 0;
        for (int attempt = 0; attempt < wanted * 8 && placed < wanted; attempt++) {
            BlockPos pos = context.getOrigin().add(MathHelper.nextBetween(random, -RADIUS, RADIUS), MathHelper.nextBetween(random, -1, 1), MathHelper.nextBetween(random, -RADIUS, RADIUS));
            if (place(world, pos, FACES[random.nextInt(FACES.length)])) {
                placed++;
            }
        }
        return placed > 0;
    }

    private static boolean place(StructureWorldAccess world, BlockPos pos, Direction face) {
        BlockState state = world.getBlockState(pos);
        BlockState base = state.isAir() ? ModBlocks.LAMPENFLORA.getDefaultState() : state.isOf(ModBlocks.LAMPENFLORA) ? state : null;
        if (base == null || base.get(MultifaceBlock.getProperty(face)) || !MultifaceBlock.canGrowOn(world, pos, face)) {
            return false;
        }
        world.setBlockState(pos, base.with(MultifaceBlock.getProperty(face), true), Block.NOTIFY_LISTENERS);
        return true;
    }
}
