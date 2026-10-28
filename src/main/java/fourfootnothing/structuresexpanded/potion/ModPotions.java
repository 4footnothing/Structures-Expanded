package fourfootnothing.structuresexpanded.potion;

import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.registry.FabricBrewingRecipeRegistryBuilder;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

// Copper Cure: awkward + raw copper = 0:15, + copper ingot = 0:45, + copper block = 2:00 (splash/lingering/arrows work as usual).
// Heated Up: same steps from Fire Resistance (awkward + magma cream is vanilla's Fire Resistance): + magma cream, + blaze powder, + blaze rod.
// Negotiator: 5:00, not brewable (wandering traders sell it, effect/Negotiator).
public class ModPotions {

    public static final RegistryEntry<Potion> COPPER_CURE = register("copper_cure", 15);
    public static final RegistryEntry<Potion> LONG_COPPER_CURE = register("long_copper_cure", 45);
    public static final RegistryEntry<Potion> LONGER_COPPER_CURE = register("longer_copper_cure", 120);
    public static final RegistryEntry<Potion> HEATED_UP = register("heated_up", "heated_up", ModEffects.HEATED_UP, 15);
    public static final RegistryEntry<Potion> LONG_HEATED_UP = register("long_heated_up", "heated_up", ModEffects.HEATED_UP, 45);
    public static final RegistryEntry<Potion> LONGER_HEATED_UP = register("longer_heated_up", "heated_up", ModEffects.HEATED_UP, 120);
    public static final RegistryEntry<Potion> NEGOTIATOR = register("negotiator", "negotiator", ModEffects.NEGOTIATOR, 300);

    public static void register() {
        FabricBrewingRecipeRegistryBuilder.BUILD.register(builder -> {
            builder.registerPotionRecipe(Potions.AWKWARD, Items.RAW_COPPER, COPPER_CURE);
            builder.registerPotionRecipe(COPPER_CURE, Items.COPPER_INGOT, LONG_COPPER_CURE);
            builder.registerPotionRecipe(LONG_COPPER_CURE, Items.COPPER_BLOCK, LONGER_COPPER_CURE);
            builder.registerPotionRecipe(Potions.FIRE_RESISTANCE, Items.MAGMA_CREAM, HEATED_UP);
            builder.registerPotionRecipe(HEATED_UP, Items.BLAZE_POWDER, LONG_HEATED_UP);
            builder.registerPotionRecipe(LONG_HEATED_UP, Items.BLAZE_ROD, LONGER_HEATED_UP);
        });
    }

    // All three share the "copper_cure" name, so they're all called Copper Cure.
    private static RegistryEntry<Potion> register(String id, int seconds) {
        return register(id, "copper_cure", ModEffects.COPPER_CURE, seconds);
    }

    // name = the shared translation name (item.minecraft.potion.effect.<name>).
    private static RegistryEntry<Potion> register(String id, String name, RegistryEntry<StatusEffect> effect, int seconds) {
        return Registry.registerReference(Registries.POTION, Identifier.of("structuresexpanded", id), new Potion(name, new StatusEffectInstance(effect, seconds * 20)));
    }
}
