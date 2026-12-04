package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Set;

// Every recipe of ours only crafts for players who unlocked it (CraftingScreenHandlerMixin), like vanilla with limited crafting: an advancement
// unlocks it (advancement/recipes/* on getting an ingredient, made by claude-notes/gen_recipe_unlocks_nov9.js, or a visible one's reward).
// The LOCKED ones below are also never made by crafters (CrafterBlockMixin).
// Fertiliser book: Nature's Gift. Illager camp locator: Defensive Win (stopping Alexnoseder's revenge raid). Ice spire locator: Cold Feet (finding one). Heavy Blow book: Sword for Hire. Logger, Hasty and
// Rocketry books, Boosted Carrot, Enderman Pearl, Insomniac, Enchanted Golden Apple: Logger, Miner, Mile High Club, Giddy Up, Teleporter, Late Nights, E-Gap.
// Long Road Carrot, Portal Pearl: Taking the Long Road, Portal Gun.
public class LockedRecipes {

    private static final Set<RegistryKey<Recipe<?>>> LOCKED = Set.of(
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("fertiliser_book")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("illager_camp_locator")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("ice_spire_locator")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("logger_book")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("hasty_book")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("heavy_blow_book")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("rocketry_book")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("boosted_carrot")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("long_road_carrot")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("portal_pearl")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("enderman_pearl")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("insomniac")),
            RegistryKey.of(RegistryKeys.RECIPE, Structuresexpanded.id("enchanted_golden_apple")));

    public static boolean mayCraft(ServerPlayerEntity player, RecipeEntry<?> recipe) {
        return !recipe.id().getValue().getNamespace().equals(Structuresexpanded.MOD_ID) || player.getRecipeBook().isUnlocked(recipe.id());
    }

    public static boolean isLocked(RecipeEntry<?> recipe) {
        return LOCKED.contains(recipe.id());
    }
}
