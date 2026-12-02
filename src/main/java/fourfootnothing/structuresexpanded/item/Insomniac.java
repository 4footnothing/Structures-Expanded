package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.type.ConsumableComponents;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.item.consume.ApplyEffectsConsumeEffect;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Rarity;

// Insomniac: bread in 8 phantom membranes (locked recipe). Eating it gives Insomniac until death: no phantoms spawn on you.
// Late Nights (10 days without sleep) gives one and unlocks the recipe. Texture: bread wrapped in membrane (claude-notes/gen_insomniac_dec2.js).
public class Insomniac {

    public static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("insomniac"));
    public static final Item ITEM = new Item(new Item.Settings().registryKey(KEY).rarity(Rarity.RARE)
            .food(new FoodComponent.Builder().nutrition(5).saturationModifier(0.6F).alwaysEdible().build(), // bread's food, eaten even when full
                    ConsumableComponents.food().consumeEffect(new ApplyEffectsConsumeEffect(
                            new StatusEffectInstance(ModEffects.INSOMNIAC, StatusEffectInstance.INFINITE, 0, false, false, true))).build()));

    public static void register() {
        Registry.register(Registries.ITEM, KEY, ITEM);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(entries -> entries.addAfter(Items.BREAD, ITEM));
    }
}
