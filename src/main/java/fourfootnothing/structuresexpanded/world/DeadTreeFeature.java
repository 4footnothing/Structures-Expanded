package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

// A small patch of dead trees (red desert): 1-3 bare oak trunks 3-6 high within 5 blocks, each with up to 3 stubby branches. On sand only.
public class DeadTreeFeature extends Feature<DefaultFeatureConfig> {

    public DeadTreeFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        Random random = context.getRandom();
        boolean grown = false;
        for (int trees = 1 + random.nextInt(3); trees > 0; trees--) {
            BlockPos base = world.getTopPosition(Heightmap.Type.WORLD_SURFACE_WG, context.getOrigin().add(random.nextBetween(-5, 5), 0, random.nextBetween(-5, 5)));
            if (!world.getBlockState(base.down()).isIn(BlockTags.SAND) || !world.getBlockState(base).isReplaceable() || !world.getFluidState(base).isEmpty()) {
                continue;
            }
            int height = 3 + random.nextInt(4);
            for (int y = 0; y < height; y++) {
                world.setBlockState(base.up(y), Blocks.OAK_LOG.getDefaultState(), 2);
            }
            for (int branches = random.nextInt(4); branches > 0; branches--) {
                Direction side = Direction.Type.HORIZONTAL.random(random);
                BlockPos branch = base.up(1 + random.nextInt(height - 1)).offset(side);
                if (world.isAir(branch)) {
                    world.setBlockState(branch, Blocks.OAK_LOG.getDefaultState().with(PillarBlock.AXIS, side.getAxis()), 2);
                    if (random.nextBoolean() && world.isAir(branch.offset(side).up())) {
                        world.setBlockState(branch.offset(side).up(), Blocks.OAK_LOG.getDefaultState(), 2); // an upturned tip
                    }
                }
            }
            grown = true;
        }
        return grown;
    }
}
