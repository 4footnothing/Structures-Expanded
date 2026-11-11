package fourfootnothing.structuresexpanded.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.TestableWorld;
import net.minecraft.world.gen.feature.TreeFeatureConfig;
import net.minecraft.world.gen.foliage.FoliagePlacer;
import net.minecraft.world.gen.trunk.TrunkPlacer;
import net.minecraft.world.gen.trunk.TrunkPlacerType;

import java.util.List;
import java.util.function.BiConsumer;

// Giant spruce: vanilla's giant (2x2) trunk placer made 3x3 around the start, the middle column one block taller like vanilla's corner.
// The foliage node sits over the middle with radius 1 so a mega pine crown covers the wider trunk.
public class GiantSpruceTrunkPlacer extends TrunkPlacer {

    public static final MapCodec<GiantSpruceTrunkPlacer> CODEC = RecordCodecBuilder.mapCodec(instance -> fillTrunkPlacerFields(instance)
            .apply(instance, GiantSpruceTrunkPlacer::new));

    public GiantSpruceTrunkPlacer(int baseHeight, int firstRandomHeight, int secondRandomHeight) {
        super(baseHeight, firstRandomHeight, secondRandomHeight);
    }

    @Override
    protected TrunkPlacerType<?> getType() {
        return ModFeatures.GIANT_SPRUCE_TRUNK_PLACER;
    }

    @Override
    public List<FoliagePlacer.TreeNode> generate(TestableWorld world, BiConsumer<BlockPos, BlockState> replacer, Random random, int height,
                                                 BlockPos startPos, TreeFeatureConfig config) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                setToDirt(world, replacer, random, pos.set(startPos, dx, -1, dz), config);
                int top = dx == 0 && dz == 0 ? height : height - 1;
                for (int y = 0; y < top; y++) {
                    trySetState(world, replacer, random, pos.set(startPos, dx, y, dz), config);
                }
            }
        }
        return List.of(new FoliagePlacer.TreeNode(startPos.up(height), 1, false));
    }
}
