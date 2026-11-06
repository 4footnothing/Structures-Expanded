package fourfootnothing.structuresexpanded.potion;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.recipe.v1.ingredient.DefaultCustomIngredients;
import net.fabricmc.fabric.api.registry.FabricBrewingRecipeRegistryBuilder;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

// Copper Cure: awkward + raw copper = 0:15, + copper ingot = 0:45, + copper block = 2:00 (splash/lingering/arrows work as usual).
// Heated Up: same steps from Fire Resistance (awkward + magma cream is vanilla's Fire Resistance): + magma cream, + blaze powder, + blaze rod.
// Golden Touch: Regeneration (awkward + ghast tear) + gold nugget = 0:10, + gold ingot = 0:30, + gold block = 1:00; splash and arrows a tenth.
// Negotiator: 5:00, not brewable (wandering traders sell it, effect/Negotiator).
// Everlasting Swiftness (Speed I) and Rower last until death (milk-proof, LivingEntityMixin) and only brew for players with their advancement
// (LockedBrews): long Swiftness + a Swiftness II potion as the ingredient; Swiftness II + a water bucket. Their II versions (Speed II; boats 5x):
// Everlasting Swiftness + sugar (I COULD Walk 500 Miles), Rower + a diamond shovel (Rowing Across The Channel).
public class ModPotions {

    public static final RegistryEntry<Potion> COPPER_CURE = register("copper_cure", 15);
    public static final RegistryEntry<Potion> LONG_COPPER_CURE = register("long_copper_cure", 45);
    public static final RegistryEntry<Potion> LONGER_COPPER_CURE = register("longer_copper_cure", 120);
    public static final RegistryEntry<Potion> HEATED_UP = register("heated_up", "heated_up", ModEffects.HEATED_UP, 15);
    public static final RegistryEntry<Potion> LONG_HEATED_UP = register("long_heated_up", "heated_up", ModEffects.HEATED_UP, 45);
    public static final RegistryEntry<Potion> LONGER_HEATED_UP = register("longer_heated_up", "heated_up", ModEffects.HEATED_UP, 120);
    public static final RegistryEntry<Potion> GOLDEN_TOUCH = register("golden_touch", "golden_touch", ModEffects.GOLDEN_TOUCH, 10);
    public static final RegistryEntry<Potion> LONG_GOLDEN_TOUCH = register("long_golden_touch", "golden_touch", ModEffects.GOLDEN_TOUCH, 30);
    public static final RegistryEntry<Potion> LONGER_GOLDEN_TOUCH = register("longer_golden_touch", "golden_touch", ModEffects.GOLDEN_TOUCH, 60);
    public static final RegistryEntry<Potion> NEGOTIATOR = register("negotiator", "negotiator", ModEffects.NEGOTIATOR, 300);
    public static final RegistryEntry<Potion> ICE_WALKER = register("ice_walker", "ice_walker", ModEffects.ICE_WALKER, 120);
    public static final RegistryEntry<Potion> LONG_ICE_WALKER = register("long_ice_walker", "ice_walker", ModEffects.ICE_WALKER, 240);
    public static final RegistryEntry<Potion> EVERLASTING_SPEED = forever("everlasting_speed", StatusEffects.SPEED);
    public static final RegistryEntry<Potion> ROWER = forever("rower", ModEffects.ROWER);
    public static final RegistryEntry<Potion> EVERLASTING_SPEED_2 = forever("everlasting_speed_2", StatusEffects.SPEED, 1);
    public static final RegistryEntry<Potion> ROWER_2 = forever("rower_2", ModEffects.ROWER, 1);

    public static void register() {
        FabricBrewingRecipeRegistryBuilder.BUILD.register(builder -> {
            builder.registerPotionRecipe(Potions.AWKWARD, Items.RAW_COPPER, COPPER_CURE);
            builder.registerPotionRecipe(Potions.MUNDANE, ModBlocks.ICEOLITE, ICE_WALKER);
            builder.registerPotionRecipe(ICE_WALKER, ModBlocks.HARDENED_ICEOLITE, LONG_ICE_WALKER);
            builder.registerPotionRecipe(COPPER_CURE, Items.COPPER_INGOT, LONG_COPPER_CURE);
            builder.registerPotionRecipe(LONG_COPPER_CURE, Items.COPPER_BLOCK, LONGER_COPPER_CURE);
            builder.registerPotionRecipe(Potions.FIRE_RESISTANCE, Items.MAGMA_CREAM, HEATED_UP);
            builder.registerPotionRecipe(HEATED_UP, Items.BLAZE_POWDER, LONG_HEATED_UP);
            builder.registerPotionRecipe(LONG_HEATED_UP, Items.BLAZE_ROD, LONGER_HEATED_UP);
            builder.registerPotionRecipe(Potions.REGENERATION, Items.GOLD_NUGGET, GOLDEN_TOUCH);
            builder.registerPotionRecipe(GOLDEN_TOUCH, Items.GOLD_INGOT, LONG_GOLDEN_TOUCH);
            builder.registerPotionRecipe(LONG_GOLDEN_TOUCH, Items.GOLD_BLOCK, LONGER_GOLDEN_TOUCH);
            builder.registerPotionRecipe(Potions.LONG_SWIFTNESS, DefaultCustomIngredients.components(PotionContentsComponent.createStack(Items.POTION, Potions.STRONG_SWIFTNESS)), EVERLASTING_SPEED);
            builder.registerPotionRecipe(Potions.STRONG_SWIFTNESS, Ingredient.ofItem(Items.WATER_BUCKET), ROWER);
            builder.registerPotionRecipe(EVERLASTING_SPEED, Items.SUGAR, EVERLASTING_SPEED_2);
            builder.registerPotionRecipe(ROWER, Items.DIAMOND_SHOVEL, ROWER_2);
        });
    }

    // All three share the "copper_cure" name, so they're all called Copper Cure.
    private static RegistryEntry<Potion> register(String id, int seconds) {
        return register(id, "copper_cure", ModEffects.COPPER_CURE, seconds);
    }

    // No particles round the drinker (AbstractClientPlayerEntityMixin keeps never-ending Speed off the FOV too). The bottle would lose its colour
    // with them, so PotionContentsComponentMixin gives Everlasting Swiftness Swiftness' colour.
    private static RegistryEntry<Potion> forever(String id, RegistryEntry<StatusEffect> effect) {
        return forever(id, effect, 0);
    }

    private static RegistryEntry<Potion> forever(String id, RegistryEntry<StatusEffect> effect, int amplifier) {
        return Registry.registerReference(Registries.POTION, Identifier.of("structuresexpanded", id), new Potion(id, new StatusEffectInstance(effect, StatusEffectInstance.INFINITE, amplifier, false, false, true)));
    }

    // name = the shared translation name (item.minecraft.potion.effect.<name>).
    private static RegistryEntry<Potion> register(String id, String name, RegistryEntry<StatusEffect> effect, int seconds) {
        return Registry.registerReference(Registries.POTION, Identifier.of("structuresexpanded", id), new Potion(name, new StatusEffectInstance(effect, seconds * 20)));
    }
}
