package fourfootnothing.structuresexpanded.mixin.screen;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.item.LockedRecipes;
import net.minecraft.inventory.CraftingResultInventory;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CraftingScreenHandler.class)
public abstract class CraftingScreenHandlerMixin {

    // Locked recipes (LockedRecipes) give no result until the player has unlocked them.
    @WrapOperation(method = "updateResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/inventory/CraftingResultInventory;shouldCraftRecipe(Lnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/recipe/RecipeEntry;)Z"))
    private static boolean structuresexpanded$lockedRecipes(CraftingResultInventory inventory, ServerPlayerEntity player, RecipeEntry<?> recipe, Operation<Boolean> original) {
        return original.call(inventory, player, recipe) && LockedRecipes.mayCraft(player, recipe);
    }
}
