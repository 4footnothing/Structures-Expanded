package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Set;

// Recipes that only work for players who unlocked them (CraftingScreenHandlerMixin); crafters never make them (CrafterBlockMixin).
// Fertiliser book: Nature's Gift. Illager camp locator: Defensive Win (stopping Alexnoseder's revenge raid). Ice spire locator: Class Dismissed. Logger, Hasty and
// Rocketry books, Boosted Carrot, Enderman Pearl, Insomniac, Enchanted Golden Apple: Logger, Miner, Mile High Club, Giddy Up, Teleporter, Late Nights, E-Gap.
public class LockedRecipes {

    private static final Set<RegistryKey<Recipe<?>>> LOCKED = Set.of(
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("fertiliser_book")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("illager_camp_locator")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("ice_spire_locator")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("logger_book")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("hasty_book")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("rocketry_book")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("boosted_carrot")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("enderman_pearl")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("insomniac")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("enchanted_golden_apple")));

    public static boolean mayCraft(ServerPlayerEntity player, RecipeEntry<?> recipe) {
        return !isLocked(recipe) || player.getRecipeBook().isUnlocked(recipe.id());
    }

    public static boolean isLocked(RecipeEntry<?> recipe) {
        return LOCKED.contains(recipe.id());
    }
}
