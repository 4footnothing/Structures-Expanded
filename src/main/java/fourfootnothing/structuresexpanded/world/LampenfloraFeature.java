package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.GlowLichenBlock;
import net.minecraft.block.MultifaceBlock;
import net.minecraft.block.MultifaceGrower;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.ArrayList;
import java.util.List;

// A connected clump of 4-12 lampenflora faces: one on a floor or wall by the spot, then spread face to face the way bone meal spreads it.
public class LampenfloraFeature extends Feature<DefaultFeatureConfig> {

    private static final int MIN = 4, MAX = 12, START_TRIES = 16, SPREAD_TRIES = 6;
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
        List<BlockPos> clump = new ArrayList<>();
        for (int i = 0; i < START_TRIES && clump.isEmpty(); i++) {
            BlockPos pos = context.getOrigin().add(random.nextInt(3) - 1, random.nextInt(2), random.nextInt(3) - 1); // one up too: in lush caves the spot may be a carpet
            if (start(world, pos, FACES[random.nextInt(FACES.length)])) {
                clump.add(pos);
            }
        }
        if (clump.isEmpty()) {
            return false;
        }
        MultifaceGrower grower = ((GlowLichenBlock) ModBlocks.LAMPENFLORA).getGrower();
        int wanted = MathHelper.nextBetween(random, MIN, MAX);
        for (int i = 0; i < wanted * SPREAD_TRIES && clump.size() < wanted; i++) {
            BlockPos from = clump.get(random.nextInt(clump.size()));
            grower.grow(world.getBlockState(from), world, from, random).ifPresent(grown -> clump.add(grown.pos()));
        }
        return true;
    }

    private static boolean start(StructureWorldAccess world, BlockPos pos, Direction face) {
        BlockState state = world.getBlockState(pos);
        if (!state.isAir() || !MultifaceBlock.canGrowOn(world, pos, face)) {
            return false;
        }
        world.setBlockState(pos, ModBlocks.LAMPENFLORA.getDefaultState().with(MultifaceBlock.getProperty(face), true), Block.NOTIFY_LISTENERS);
        return true;
    }
}
