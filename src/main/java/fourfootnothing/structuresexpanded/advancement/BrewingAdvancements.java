package fourfootnothing.structuresexpanded.advancement;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potions;
import net.minecraft.recipe.BrewingRecipeRegistry;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

// What We Brewing (every brewing ingredient used once) and Class In Concoctions (every potion, splash and lingering potion a brewing
// stand can make from a water bottle), for the last player who opened the stand (BrewingStandBlockEntityMixin). Both lists are worked out
// from the brewing recipes at start (a walk from the water bottle), so the mod's potions count; the JSON lists them (logged if they differ).
public final class BrewingAdvancements {

    private static final String WHAT_WE_BREWING = "potion/what_we_brewing", CLASS_IN_CONCOCTIONS = "potion/class_in_concoctions";
    private static final int BOTTLES = 3;
    private static Set<String> ingredients = Set.of(), variants = Set.of();

    private BrewingAdvancements() {
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(BrewingAdvancements::build);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> build(server));
    }

    // A stand finished brewing: before = its three bottle slots before, after = the same slots now.
    public static void brewed(ServerPlayerEntity player, ItemStack ingredient, List<ItemStack> before, List<ItemStack> after) {
        boolean any = false;
        for (int i = 0; i < BOTTLES; i++) {
            if (!ItemStack.areEqual(before.get(i), after.get(i))) {
                any = true;
                String variant = variant(after.get(i));
                if (variant != null && variants.contains(variant)) {
                    ProgressAdvancements.grant(player, CLASS_IN_CONCOCTIONS, variant);
                }
            }
        }
        if (any && ingredients.contains(ingredient(ingredient))) {
            ProgressAdvancements.grant(player, WHAT_WE_BREWING, ingredient(ingredient));
        }
    }

    private static void build(MinecraftServer server) {
        BrewingRecipeRegistry registry = server.getBrewingRecipeRegistry();
        List<ItemStack> candidates = new ArrayList<>(Registries.ITEM.stream().map(ItemStack::new).filter(registry::isValidIngredient).toList());
        Registries.POTION.streamEntries().forEach(potion -> Stream.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION) // potions as ingredients
                .map(item -> PotionContentsComponent.createStack(item, potion)).filter(registry::isValidIngredient).forEach(candidates::add));
        Set<String> used = new LinkedHashSet<>(), reached = new LinkedHashSet<>();
        ItemStack water = PotionContentsComponent.createStack(Items.POTION, Potions.WATER);
        Set<String> seen = new LinkedHashSet<>(List.of(variant(water)));
        Deque<ItemStack> queue = new ArrayDeque<>(List.of(water));
        while (!queue.isEmpty()) {
            ItemStack bottle = queue.poll();
            for (ItemStack ingredient : candidates) {
                ItemStack brewed = registry.craft(ingredient, bottle);
                String variant = variant(brewed);
                if (ItemStack.areEqual(brewed, bottle) || variant == null) {
                    continue;
                }
                used.add(ingredient(ingredient));
                if (seen.add(variant)) {
                    reached.add(variant);
                    queue.add(brewed);
                }
            }
        }
        ingredients = used;
        variants = reached;
        ProgressAdvancements.checkCriteria(server, WHAT_WE_BREWING, used);
        ProgressAdvancements.checkCriteria(server, CLASS_IN_CONCOCTIONS, reached);
    }

    private static String ingredient(ItemStack stack) {
        return Registries.ITEM.getId(stack.getItem()).getPath();
    }

    // "splash_potion/strong_swiftness"; null if not a potion.
    private static @Nullable String variant(ItemStack stack) {
        return stack.getOrDefault(DataComponentTypes.POTION_CONTENTS, PotionContentsComponent.DEFAULT).potion().flatMap(RegistryEntry::getKey)
                .map(key -> Registries.ITEM.getId(stack.getItem()).getPath() + "/" + key.getValue().getPath()).orElse(null);
    }
}
