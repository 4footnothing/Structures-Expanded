package fourfootnothing.structuresexpanded.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.FeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;
import net.minecraft.world.gen.stateprovider.BlockStateProvider;

import java.util.ArrayList;
import java.util.List;

// A group of cave floor plants in touching blocks (mycena): the first at the origin, each next one beside one already placed (same level, or a step up / down); a group smaller than count's minimum is taken away again.
public class CavePatchFeature extends Feature<CavePatchFeature.Config> {

    // plant: block to place, count: blocks in the group.
    public record Config(BlockStateProvider plant, IntProvider count) implements FeatureConfig {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.TYPE_CODEC.fieldOf("plant").forGetter(Config::plant),
                IntProvider.createValidatingCodec(1, 32).fieldOf("count").forGetter(Config::count)
        ).apply(instance, Config::new));
    }

    private static final int[] STEPS = {0, 1, -1};

    public CavePatchFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<Config> context) {
        StructureWorldAccess world = context.getWorld();
        Random random = context.getRandom();
        Config config = context.getConfig();
        if (!world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_PLANTS) || !place(world, random, config, context.getOrigin())) {
            return false;
        }
        List<BlockPos> placed = new ArrayList<>(List.of(context.getOrigin()));
        int wanted = config.count().get(random);
        for (int attempt = 0; attempt < wanted * 8 && placed.size() < wanted; attempt++) {
            BlockPos side = placed.get(random.nextInt(placed.size())).offset(Direction.Type.HORIZONTAL.random(random));
            for (int step : STEPS) {
                if (place(world, random, config, side.up(step))) {
                    placed.add(side.up(step));
                    break;
                }
            }
        }
        if (placed.size() < config.count().getMin()) {
            placed.forEach(pos -> world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2)); // no room for a whole group: none at all
            return false;
        }
        return true;
    }

    private static boolean place(StructureWorldAccess world, Random random, Config config, BlockPos pos) {
        BlockState state = config.plant().get(random, pos);
        if (!world.isAir(pos) || !state.canPlaceAt(world, pos)) {
            return false;
        }
        world.setBlockState(pos, state, 2);
        return true;
    }
}
