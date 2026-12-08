package fourfootnothing.structuresexpanded.settings;

import net.fabricmc.fabric.api.gamerule.v1.CustomGameRuleCategory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.gamerule.v1.rule.EnumRule;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.GameRules;

// Per-world "Structures Expanded Settings" in three sections: World Generation, Flora, Optimisation (stored as game rules, so they save with the world and work on servers too).
public class StructureSettings {

    public enum EntityAmount {
        ORIGINAL(0.0), REDUCE_25(0.25), REDUCE_50(0.5);

        public final double removedShare;

        EntityAmount(double removedShare) {
            this.removedShare = removedShare;
        }

        public Text text() {
            return Text.translatable("structuresexpanded.settings.entity_amount." + name().toLowerCase());
        }
    }

    public static final CustomGameRuleCategory WORLDGEN = category("worldgen");
    public static final CustomGameRuleCategory FLORA = category("flora");
    public static final CustomGameRuleCategory OPTIMISATION = category("optimisation");
    // World generation (off = that part generates like vanilla). CUSTOM_WORLDGEN off turns grass, trees and river beds vanilla.
    public static final GameRules.Key<GameRules.BooleanRule> CUSTOM_WORLDGEN = GameRuleRegistry.register("structuresexpandedCustomWorldGen", WORLDGEN, GameRuleFactory.createBooleanRule(true));
    public static final GameRules.Key<GameRules.BooleanRule> NATURAL_GRASS = GameRuleRegistry.register("structuresexpandedNaturalGrass", WORLDGEN, GameRuleFactory.createBooleanRule(true));
    public static final GameRules.Key<GameRules.BooleanRule> TREE_VARIANTS = GameRuleRegistry.register("structuresexpandedTreeVariants", WORLDGEN, GameRuleFactory.createBooleanRule(true));
    public static final GameRules.Key<GameRules.BooleanRule> SPARSE_LEAVES = GameRuleRegistry.register("structuresexpandedSparseLeaves", WORLDGEN, GameRuleFactory.createBooleanRule(true)); // needs CUSTOM_PLANTS too
    public static final GameRules.Key<GameRules.BooleanRule> CUSTOM_PLANTS = GameRuleRegistry.register("structuresexpandedCustomPlants", FLORA, GameRuleFactory.createBooleanRule(true));
    public static final GameRules.Key<EnumRule<EntityAmount>> ENTITY_AMOUNT = GameRuleRegistry.register("structuresexpandedEntityAmount", OPTIMISATION, GameRuleFactory.createEnumRule(EntityAmount.ORIGINAL));
    public static final GameRules.Key<GameRules.BooleanRule> PAINTINGS = GameRuleRegistry.register("structuresexpandedPaintings", OPTIMISATION, GameRuleFactory.createBooleanRule(true));
    public static final GameRules.Key<GameRules.BooleanRule> ITEM_FRAMES = GameRuleRegistry.register("structuresexpandedItemFrames", OPTIMISATION, GameRuleFactory.createBooleanRule(true));
    public static final GameRules.Key<GameRules.BooleanRule> ARMOR_STANDS = GameRuleRegistry.register("structuresexpandedArmorStands", OPTIMISATION, GameRuleFactory.createBooleanRule(true));
    // Locator books: several threads + remembered spots; how many nearest structures they list (fewer = the search stops sooner).
    public static final GameRules.Key<GameRules.BooleanRule> FAST_SEARCH = GameRuleRegistry.register("structuresexpandedFastSearch", OPTIMISATION, GameRuleFactory.createBooleanRule(true));
    public static final GameRules.Key<GameRules.IntRule> LOCATOR_TIMEOUT = GameRuleRegistry.register("structuresexpandedLocatorTimeout", OPTIMISATION, GameRuleFactory.createIntRule(120, 5, 3600)); // seconds a locator book searches at most
    public static final GameRules.Key<GameRules.IntRule> LOCATOR_RESULTS = GameRuleRegistry.register("structuresexpandedLocatorResults", OPTIMISATION, GameRuleFactory.createIntRule(1, 1, 3)); // just the nearest: each one more widens the search

    private static CustomGameRuleCategory category(String name) {
        return new CustomGameRuleCategory(Identifier.of("structuresexpanded", name), Text.translatable("structuresexpanded.settings.category." + name));
    }

    // A changed-worldgen part (grass, trees) is on only while the master switch is on too.
    public static boolean worldgen(GameRules rules, GameRules.Key<GameRules.BooleanRule> part) {
        return rules.getBoolean(CUSTOM_WORLDGEN) && rules.getBoolean(part);
    }

    public static void register() {
        // loads the class (rules register in the static fields above)
    }
}
