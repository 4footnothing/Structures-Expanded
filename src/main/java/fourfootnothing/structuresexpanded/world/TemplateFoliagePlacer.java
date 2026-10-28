package fourfootnothing.structuresexpanded.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.TestableWorld;
import net.minecraft.world.gen.feature.TreeFeatureConfig;
import net.minecraft.world.gen.foliage.FoliagePlacer;
import net.minecraft.world.gen.foliage.FoliagePlacerType;

// The leaves of the template TemplateTrunkPlacer chose (foliage_provider block). Red wool marks optional leaves: 15% stay empty.
// Needs TemplateTrunkPlacer as the trunk_placer; radius and offset are unused.
public class TemplateFoliagePlacer extends FoliagePlacer {

    public static final MapCodec<TemplateFoliagePlacer> CODEC = RecordCodecBuilder.mapCodec(instance -> fillFoliagePlacerFields(instance)
            .apply(instance, TemplateFoliagePlacer::new));
    private static final float GAP_CHANCE = 0.15F;

    public TemplateFoliagePlacer(IntProvider radius, IntProvider offset) {
        super(radius, offset);
    }

    @Override
    protected FoliagePlacerType<?> getType() {
        return ModFeatures.TEMPLATE_FOLIAGE_PLACER;
    }

    @Override
    protected void generate(TestableWorld world, BlockPlacer placer, Random random, TreeFeatureConfig config, int trunkHeight,
                            TreeNode treeNode, int foliageHeight, int radius, int offset) {
        if (!(config.trunkPlacer instanceof TemplateTrunkPlacer trunk)) {
            return;
        }
        TemplateTrees.forEachBlock(world, trunk.folder, treeNode.getCenter(), (pos, state) -> {
            if (state.isIn(BlockTags.LEAVES) || state.isOf(Blocks.RED_WOOL) && random.nextFloat() >= GAP_CHANCE) {
                placeFoliageBlock(world, placer, random, config, pos);
            }
        });
    }

    @Override
    public int getRandomHeight(Random random, int trunkHeight, TreeFeatureConfig config) {
        return 0;
    }

    @Override
    protected boolean isInvalidForLeaves(Random random, int dx, int y, int dz, int radius, boolean giantTrunk) {
        return false;
    }
}
