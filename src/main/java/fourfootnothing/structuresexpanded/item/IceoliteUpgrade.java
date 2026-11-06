package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.registry.entry.RegistryEntry;
import org.apache.commons.lang3.function.TriConsumer;
import java.util.function.BiConsumer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.registry.entry.RegistryEntry;
import org.apache.commons.lang3.function.TriConsumer;
import java.util.function.BiConsumer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SmithingTemplateItem;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

import java.util.List;
import java.util.function.Consumer;

// Iceolite Upgrade (a smithing template for armour and elytra; the Illusioner and its Pupil drop one, two come from one with 7 diamonds and an iceolite block,
// recipe/iceolite_upgrade_smithing_template): in a smithing table with any armour piece and a hardened iceolite, the piece gets +1 armour
// toughness, once (IceoliteUpgradeRecipe). Kept as a mark in its custom data; where the game reads an item's modifiers (ItemStackMixin) its
// own toughness comes through 1 higher, so it carries over a diamond -> netherite upgrade (which copies custom data) on netherite's stats.
public final class IceoliteUpgrade {

    private static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("iceolite_upgrade_smithing_template"));
    public static final Item ITEM = Registry.register(Registries.ITEM, KEY, new Template(new Item.Settings().registryKey(KEY).rarity(Rarity.UNCOMMON)));
    public static final RecipeSerializer<IceoliteUpgradeRecipe> SERIALIZER = Registry.register(Registries.RECIPE_SERIALIZER,
            Structuresexpanded.id("iceolite_upgrade"), new IceoliteUpgradeRecipe.Serializer());
    private static final String MARK = "structuresexpanded:iceolite_upgrade";
    private static final double TOUGHNESS = 1;

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> entries.addAfter(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, ITEM));
    }

    public static boolean isUpgraded(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.contains(MARK);
    }

    static ItemStack upgrade(ItemStack base) {
        ItemStack upgraded = base.copyWithCount(1);
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, upgraded, nbt -> nbt.putBoolean(MARK, true));
        return upgraded;
    }

    // What reads this item's modifiers for 'slot' (worn: an EquipmentSlot; tooltip: its AttributeModifierSlot), so an upgraded piece's own
    // armour toughness modifier comes through 1 higher: one tooltip line, and after diamond -> netherite netherite's value underneath.
    public static <T> T wrap(ItemStack stack, Object slot, T reader) {
        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        boolean worn = equippable != null && (slot == equippable.slot() || slot == AttributeModifierSlot.forEquipmentSlot(equippable.slot()));
        @SuppressWarnings("unchecked")
        T wrapped = worn && isUpgraded(stack) ? (T) new Bump(reader, equippable.slot()) : reader;
        return wrapped;
    }

    // After the item's modifiers: a piece that had no toughness modifier of its own gets the +1 as its own line.
    public static void finish(Object reader) {
        if (reader instanceof Bump bump && !bump.done) {
            bump.done = true;
            EntityAttributeModifier own = new EntityAttributeModifier(Structuresexpanded.id("iceolite_upgrade_" + bump.slot.getName()), TOUGHNESS, EntityAttributeModifier.Operation.ADD_VALUE);
            bump.pass(EntityAttributes.ARMOR_TOUGHNESS, own, AttributeModifiersComponent.Display.getDefault());
        }
    }

    // Both kinds of reader: BiConsumer (worn) and TriConsumer (tooltip); the first plain toughness modifier comes through +1.
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static final class Bump implements BiConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier>,
            TriConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier, AttributeModifiersComponent.Display> {
        private final Object reader;
        private final EquipmentSlot slot;
        private boolean done;

        Bump(Object reader, EquipmentSlot slot) {
            this.reader = reader;
            this.slot = slot;
        }

        @Override
        public void accept(RegistryEntry<EntityAttribute> attribute, EntityAttributeModifier modifier) {
            accept(attribute, modifier, AttributeModifiersComponent.Display.getDefault());
        }

        @Override
        public void accept(RegistryEntry<EntityAttribute> attribute, EntityAttributeModifier modifier, AttributeModifiersComponent.Display display) {
            if (!done && attribute.equals(EntityAttributes.ARMOR_TOUGHNESS) && modifier.operation() == EntityAttributeModifier.Operation.ADD_VALUE) {
                done = true;
                modifier = new EntityAttributeModifier(modifier.id(), modifier.value() + TOUGHNESS, modifier.operation());
            }
            pass(attribute, modifier, display);
        }

        void pass(RegistryEntry<EntityAttribute> attribute, EntityAttributeModifier modifier, AttributeModifiersComponent.Display display) {
            if (reader instanceof TriConsumer tri) {
                tri.accept(attribute, modifier, display);
            } else {
                ((BiConsumer) reader).accept(attribute, modifier);
            }
        }
    }

    // Shown like the netherite upgrade: the item is a Smithing Template, the line under it says which.
    private static final class Template extends SmithingTemplateItem {

        private static final Text TITLE = Text.translatable("item.structuresexpanded.iceolite_upgrade_smithing_template.title").formatted(Formatting.GRAY);
        private static final Text APPLIES_TO = Text.translatable("item.minecraft.smithing_template.applies_to").formatted(Formatting.GRAY);
        private static final Text INGREDIENTS = Text.translatable("item.minecraft.smithing_template.ingredients").formatted(Formatting.GRAY);
        private static final Text ARMOUR = Text.translatable("item.structuresexpanded.iceolite_upgrade_smithing_template.applies_to").formatted(Formatting.BLUE);
        private static final Text HARDENED = Text.translatable("item.structuresexpanded.hardened_iceolite").formatted(Formatting.BLUE);

        Template(Settings settings) {
            super(ARMOUR, HARDENED, Text.translatable("item.structuresexpanded.iceolite_upgrade_smithing_template.base_slot_description"),
                    Text.translatable("item.structuresexpanded.iceolite_upgrade_smithing_template.additions_slot_description"),
                    List.of(Identifier.ofVanilla("container/slot/helmet"), Identifier.ofVanilla("container/slot/chestplate"),
                            Identifier.ofVanilla("container/slot/leggings"), Identifier.ofVanilla("container/slot/boots")),
                    List.of(Identifier.ofVanilla("container/slot/ingot")), settings);
        }

        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, TooltipDisplayComponent displayComponent, Consumer<Text> textConsumer, TooltipType type) {
            textConsumer.accept(TITLE);
            textConsumer.accept(ScreenTexts.EMPTY);
            textConsumer.accept(APPLIES_TO);
            textConsumer.accept(ScreenTexts.space().append(ARMOUR));
            textConsumer.accept(INGREDIENTS);
            textConsumer.accept(ScreenTexts.space().append(HARDENED));
        }
    }
}
