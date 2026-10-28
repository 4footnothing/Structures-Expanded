package fourfootnothing.structuresexpanded.mixin.block;

import fourfootnothing.structuresexpanded.item.LockedRecipes;
import net.minecraft.block.CrafterBlock;
import net.minecraft.recipe.CraftingRecipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(CrafterBlock.class)
public abstract class CrafterBlockMixin {

    // Crafters have no player to unlock recipes, so they never craft the locked ones.
    @Inject(method = "getCraftingRecipe", at = @At("RETURN"), cancellable = true)
    private static void structuresexpanded$lockedRecipes(ServerWorld world, CraftingRecipeInput input, CallbackInfoReturnable<Optional<RecipeEntry<CraftingRecipe>>> cir) {
        if (cir.getReturnValue().filter(LockedRecipes::isLocked).isPresent()) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
