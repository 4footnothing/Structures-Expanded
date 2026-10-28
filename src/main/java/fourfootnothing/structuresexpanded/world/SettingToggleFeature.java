package fourfootnothing.structuresexpanded.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.FeatureConfig;
import net.minecraft.world.gen.feature.PlacedFeature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.stream.Stream;

// Runs our worldgen when its Structures Expanded setting is on, or vanilla's when it's off.
// The chances keep vanilla's amount: e.g. vanilla's 10 grass scatters per chunk become 3 of our patches (enabled_chance 0.3).
public class SettingToggleFeature extends Feature<SettingToggleFeature.Config> {

    public enum Setting implements StringIdentifiable {
        NATURAL_GRASS("natural_grass", StructureSettings.NATURAL_GRASS),
        TREE_VARIANTS("tree_variants", StructureSettings.TREE_VARIANTS),
        CUSTOM_PLANTS("custom_plants", StructureSettings.CUSTOM_PLANTS); // not under the Custom World Generation switch

        public static final Codec<Setting> CODEC = StringIdentifiable.createCodec(Setting::values);
        private final String name;
        private final GameRules.Key<GameRules.BooleanRule> rule;

        Setting(String name, GameRules.Key<GameRules.BooleanRule> rule) {
            this.name = name;
            this.rule = rule;
        }

        @Override
        public String asString() {
            return name;
        }
    }

    public record Config(Setting setting, RegistryEntry<PlacedFeature> enabled, float enabledChance,
                         RegistryEntry<PlacedFeature> disabled, float disabledChance) implements FeatureConfig {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Setting.CODEC.fieldOf("setting").forGetter(Config::setting),
                PlacedFeature.REGISTRY_CODEC.fieldOf("enabled").forGetter(Config::enabled),
                Codec.floatRange(0, 1).optionalFieldOf("enabled_chance", 1.0F).forGetter(Config::enabledChance),
                PlacedFeature.REGISTRY_CODEC.fieldOf("disabled").forGetter(Config::disabled),
                Codec.floatRange(0, 1).optionalFieldOf("disabled_chance", 1.0F).forGetter(Config::disabledChance)
        ).apply(instance, Config::new));

        // Shows the vanilla feature to biome lookups, so bone meal on grass still finds the biome's flowers.
        @Override
        public Stream<ConfiguredFeature<?, ?>> getDecoratedFeatures() {
            return this.disabled.value().getDecoratedFeatures();
        }
    }

    public SettingToggleFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<Config> context) {
        StructureWorldAccess world = context.getWorld();
        Random random = context.getRandom();
        Config config = context.getConfig();
        GameRules rules = world.toServerWorld().getGameRules();
        boolean on = config.setting() == Setting.CUSTOM_PLANTS ? rules.getBoolean(config.setting().rule) : StructureSettings.worldgen(rules, config.setting().rule);
        if (random.nextFloat() >= (on ? config.enabledChance() : config.disabledChance())) {
            return false;
        }
        return (on ? config.enabled() : config.disabled()).value().generateUnregistered(world, context.getGenerator(), random, context.getOrigin());
    }
}
