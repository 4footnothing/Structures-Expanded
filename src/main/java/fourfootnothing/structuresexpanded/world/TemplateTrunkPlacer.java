package fourfootnothing.structuresexpanded.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.BlockState;
import net.minecraft.block.PillarBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.TestableWorld;
import net.minecraft.world.gen.feature.TreeFeatureConfig;
import net.minecraft.world.gen.foliage.FoliagePlacer;
import net.minecraft.world.gen.trunk.TrunkPlacer;
import net.minecraft.world.gen.trunk.TrunkPlacerType;

import java.util.List;
import java.util.function.BiConsumer;

// Places the logs of a tree template from 'folder' (trunk_provider block, the template's log direction); TemplateFoliagePlacer adds its leaves.
// base_height should be the tallest template: the tree feature checks that much room above the trunk (vanilla's rules, so canopies merge like vanilla trees).
public class TemplateTrunkPlacer extends TrunkPlacer {

    public static final MapCodec<TemplateTrunkPlacer> CODEC = RecordCodecBuilder.mapCodec(instance -> fillTrunkPlacerFields(instance)
            .and(Identifier.CODEC.fieldOf("folder").forGetter(placer -> placer.folder))
            .apply(instance, TemplateTrunkPlacer::new));

    final Identifier folder;

    public TemplateTrunkPlacer(int baseHeight, int firstRandomHeight, int secondRandomHeight, Identifier folder) {
        super(baseHeight, firstRandomHeight, secondRandomHeight);
        this.folder = folder;
    }

    @Override
    protected TrunkPlacerType<?> getType() {
        return ModFeatures.TEMPLATE_TRUNK_PLACER;
    }

    @Override
    public List<FoliagePlacer.TreeNode> generate(TestableWorld world, BiConsumer<BlockPos, BlockState> replacer, Random random, int height,
                                                 BlockPos startPos, TreeFeatureConfig config) {
        setToDirt(world, replacer, random, startPos.down(), config);
        TemplateTrees.forEachBlock(world, folder, startPos, (pos, state) -> {
            if (state.isIn(BlockTags.LOGS)) {
                getAndSetState(world, replacer, random, pos, config,
                        log -> state.getOrEmpty(PillarBlock.AXIS).map(axis -> log.withIfExists(PillarBlock.AXIS, axis)).orElse(log));
            }
        });
        return List.of(new FoliagePlacer.TreeNode(startPos, 0, false));
    }
}
