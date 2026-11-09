package fourfootnothing.structuresexpanded.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.BlockState;
import net.minecraft.structure.rule.RuleTest;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.FeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.ArrayList;
import java.util.List;

// A clump of ore in touching target blocks (cerami in desert sandstone): the first at the origin, each next one beside one already picked; too few target blocks = no clump.
public class OreClumpFeature extends Feature<OreClumpFeature.Config> {

    public record Config(BlockState state, RuleTest target, IntProvider count) implements FeatureConfig {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockState.CODEC.fieldOf("state").forGetter(Config::state),
                RuleTest.TYPE_CODEC.fieldOf("target").forGetter(Config::target),
                IntProvider.createValidatingCodec(1, 32).fieldOf("count").forGetter(Config::count)
        ).apply(instance, Config::new));
    }

    public OreClumpFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<Config> context) {
        StructureWorldAccess world = context.getWorld();
        Random random = context.getRandom();
        Config config = context.getConfig();
        if (!config.target().test(world.getBlockState(context.getOrigin()), random)) {
            return false;
        }
        List<BlockPos> clump = new ArrayList<>(List.of(context.getOrigin()));
        int wanted = config.count().get(random);
        for (int attempt = 0; attempt < wanted * 8 && clump.size() < wanted; attempt++) {
            BlockPos next = clump.get(random.nextInt(clump.size())).offset(Direction.random(random));
            if (!clump.contains(next) && config.target().test(world.getBlockState(next), random)) {
                clump.add(next);
            }
        }
        if (clump.size() < config.count().getMin() || clump.stream().anyMatch(pos -> Direction.stream().anyMatch(side -> world.getBlockState(pos.offset(side)) == config.state()))) {
            return false; // too small, or would merge with another clump
        }
        clump.forEach(pos -> world.setBlockState(pos, config.state(), 2));
        return true;
    }
}
