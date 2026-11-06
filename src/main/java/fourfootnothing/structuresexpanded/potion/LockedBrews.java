package fourfootnothing.structuresexpanded.potion;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.recipe.BrewingRecipeRegistry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

// Brews that need an advancement: a brewing stand only makes them for the last player who opened it, if they have it
// (BrewingStandBlockEntityMixin). Everlasting Swiftness: Ultra Marathon; Rower: Row Row Row Your Boat (splash / lingering ones too).
public class LockedBrews {

    private static final Map<RegistryEntry<Potion>, String> LOCKED = Map.of(
            ModPotions.EVERLASTING_SPEED, "explorer/ultra_marathon",
            ModPotions.ROWER, "explorer/row_row_row_your_boat",
            ModPotions.EVERLASTING_SPEED_2, "explorer/i_could_walk_500_miles",
            ModPotions.ROWER_2, "explorer/rowing_across_the_channel");
    private static final int BOTTLES = 3, INGREDIENT = 3;

    // False if a bottle would turn into a locked potion the brewer hasn't unlocked.
    public static boolean mayBrew(BrewingRecipeRegistry registry, List<ItemStack> slots, @Nullable ServerPlayerEntity brewer) {
        for (int i = 0; i < BOTTLES; i++) {
            ItemStack bottle = slots.get(i), brewed = registry.craft(slots.get(INGREDIENT), bottle);
            String advancement = brewed.getOrDefault(DataComponentTypes.POTION_CONTENTS, PotionContentsComponent.DEFAULT).potion().map(LOCKED::get).orElse(null);
            if (advancement != null && !ItemStack.areEqual(brewed, bottle) && (brewer == null || !ProgressAdvancements.done(brewer, advancement))) {
                return false;
            }
        }
        return true;
    }
}
