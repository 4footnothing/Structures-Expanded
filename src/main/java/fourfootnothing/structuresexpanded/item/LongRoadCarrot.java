package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

// Long Road Carrot (Taking The Long Road gives one): fed to a horse (any horse-like mount), it gets 2x max health (healed to full) and
// +60% speed (1.5x a Boosted Carrot's +40%) for good, saved attribute modifiers. It replaces a Boosted Carrot's boost (no stacking) and
// the horse takes no more carrots after it. Foals don't inherit it (vanilla breeds from base values, not modifiers).
public final class LongRoadCarrot {

    public static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("long_road_carrot"));
    public static final FoodComponent NOTHING = new FoodComponent.Builder().nutrition(0).saturationModifier(0).alwaysEdible().build(); // both carrots: eaten, they do nothing
    public static final Item ITEM = new Item(new Item.Settings().registryKey(KEY).rarity(Rarity.EPIC).food(NOTHING));
    public static final Identifier BOOST = Structuresexpanded.id("long_road_carrot");
    private static final double HEALTH = 1, SPEED = 0.6; // x2, +60%

    public static void register() {
        Registry.register(Registries.ITEM, KEY, ITEM);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(entries -> entries.addAfter(BoostedCarrot.ITEM, ITEM));
        BoostedCarrot.feedOn(ITEM, horse -> !horse.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).hasModifier(BOOST), horse -> {
            EntityAttributeInstance speed = horse.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
            speed.removeModifier(BoostedCarrot.BOOST);
            speed.addPersistentModifier(new EntityAttributeModifier(BOOST, SPEED, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            horse.getAttributeInstance(EntityAttributes.MAX_HEALTH).addPersistentModifier(new EntityAttributeModifier(BOOST, HEALTH, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            horse.setHealth(horse.getMaxHealth());
        });
    }
}
