package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Set;

// Recipes that only work for players who unlocked them (CraftingScreenHandlerMixin); crafters never make them (CrafterBlockMixin).
// Fertiliser book: Nature's Gift. Illager camp locator: Defensive Win (stopping Alexnoseder's revenge raid).
public class LockedRecipes {

    private static final Set<RegistryKey<Recipe<?>>> LOCKED = Set.of(
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("fertiliser_book")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("illager_camp_locator")));

    public static boolean mayCraft(ServerPlayerEntity player, RecipeEntry<?> recipe) {
        return !isLocked(recipe) || player.getRecipeBook().isUnlocked(recipe.id());
    }

    public static boolean isLocked(RecipeEntry<?> recipe) {
        return LOCKED.contains(recipe.id());
    }
}
