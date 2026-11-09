package fourfootnothing.structuresexpanded.item;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.recipe.RecipeEntry;

import java.util.List;

// Every recipe of ours but the locked ones (LockedRecipes) is in each player's recipe book from the start, so the crafting table shows them.
public class OpenRecipes {

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            List<RecipeEntry<?>> open = server.getRecipeManager().values().stream()
                    .filter(recipe -> recipe.id().getValue().getNamespace().equals("structuresexpanded") && !LockedRecipes.isLocked(recipe)).toList();
            handler.getPlayer().unlockRecipes(open);
        });
    }
}
