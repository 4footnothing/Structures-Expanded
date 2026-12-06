package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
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
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import org.apache.commons.lang3.function.TriConsumer;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

// Smithing template upgrades (SmithingUpgradeRecipe: template + item + material -> the same item, once). Kept as a mark in its custom data; where the game
// reads an item's modifiers (ItemStackMixin) its own modifier for the attribute comes through higher, so it carries over a diamond -> netherite upgrade.
// Iceolite Upgrade: armour / elytra, +1 armour toughness (the Illusioner and its Pupil drop one). Cerami Upgrade: tools, swords and maces, +0.2 attack speed
// (desert ruin chests, 4%), II another +0.2. Iridium Upgrade: swords, axes, maces, tridents, +1 Life Steal (Nature's Followers chests, or crafted), II another +1.
// A II (requires) only goes on an item with its I; II templates are made from diamond blocks, one at a time, never copied, and glint.
public final class SmithingUpgrade {

    public static final SmithingUpgrade ICEOLITE = new SmithingUpgrade("iceolite_upgrade", EntityAttributes.ARMOR_TOUGHNESS, 1, stack -> {
        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        return equippable == null ? null : equippable.slot();
    }, "hardened_iceolite", List.of("helmet", "chestplate", "leggings", "boots"), "ingot", null);
    public static final SmithingUpgrade CERAMI = new SmithingUpgrade("cerami_upgrade", EntityAttributes.ATTACK_SPEED, 0.2, stack -> EquipmentSlot.MAINHAND,
            "cerami", List.of("sword", "pickaxe", "axe", "shovel", "hoe"), "amethyst_shard", null);
    public static final SmithingUpgrade CERAMI_2 = new SmithingUpgrade("cerami_upgrade_2", EntityAttributes.ATTACK_SPEED, 0.2, stack -> EquipmentSlot.MAINHAND,
            "cerami", List.of("sword", "pickaxe", "axe", "shovel", "hoe"), "amethyst_shard", CERAMI);
    public static final SmithingUpgrade IRIDIUM = new SmithingUpgrade("iridium_upgrade", Iridium.LIFE_STEAL, 1, stack -> EquipmentSlot.MAINHAND,
            "iridium", List.of("sword", "axe"), "emerald", null);
    public static final SmithingUpgrade IRIDIUM_2 = new SmithingUpgrade("iridium_upgrade_2", Iridium.LIFE_STEAL, 1, stack -> EquipmentSlot.MAINHAND,
            "iridium", List.of("sword", "axe"), "emerald", IRIDIUM);
    private static final List<SmithingUpgrade> ALL = List.of(ICEOLITE, CERAMI, CERAMI_2, IRIDIUM, IRIDIUM_2);
    private static final Map<SmithingUpgrade, Integer> STAR_COLORS = Map.of(ICEOLITE, 0x6EC8F0, CERAMI, 0xF28C28, IRIDIUM, 0x4CD964); // blue, orange, green
    private static final String ORDER = "structuresexpanded:upgrade_order"; // families in the order they were first applied (their stars' order)

    public final Item item;
    final RecipeSerializer<SmithingUpgradeRecipe> serializer;
    private final String name;
    private final RegistryEntry<EntityAttribute> attribute;
    private final double amount;
    private final Function<ItemStack, EquipmentSlot> slotOf; // where the upgraded item counts (null: nowhere)
    @Nullable
    private final SmithingUpgrade requires; // the upgrade a II goes on top of

    private SmithingUpgrade(String name, RegistryEntry<EntityAttribute> attribute, double amount, Function<ItemStack, EquipmentSlot> slotOf,
                            String material, List<String> baseIcons, String materialIcon, @Nullable SmithingUpgrade requires) {
        this.name = name;
        this.requires = requires;
        this.attribute = attribute;
        this.amount = amount;
        this.slotOf = slotOf;
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id(name + "_smithing_template"));
        item = Registry.register(Registries.ITEM, key, new Template(name + "_smithing_template", material, baseIcons, materialIcon,
                requires == null ? new Item.Settings().registryKey(key).rarity(Rarity.UNCOMMON)
                        : new Item.Settings().registryKey(key).rarity(Rarity.RARE).component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)));
        serializer = Registry.register(Registries.RECIPE_SERIALIZER, Structuresexpanded.id(name), new SmithingUpgradeRecipe.Serializer(this));
    }

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> entries.addAfter(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, ICEOLITE.item, CERAMI.item, CERAMI_2.item, IRIDIUM.item, IRIDIUM_2.item));
    }

    public boolean isUpgraded(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.contains(mark());
    }

    // Not on an item that has it already; a II only on one with its I.
    boolean canApply(ItemStack stack) {
        return !isUpgraded(stack) && (requires == null || requires.isUpgraded(stack));
    }

    ItemStack upgrade(ItemStack base) {
        ItemStack upgraded = base.copyWithCount(1);
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, upgraded, nbt -> {
            nbt.putBoolean(mark(), true);
            String order = nbt.getString(ORDER, ""), family = family().name;
            if (!List.of(order.split(",")).contains(family)) {
                nbt.putString(ORDER, order.isEmpty() ? family : order + "," + family);
            }
        });
        return upgraded;
    }

    private SmithingUpgrade family() {
        return requires == null ? this : requires;
    }

    // A star per upgrade after the item's name (client tooltip): grouped by family, families in the order they were first applied
    // (items upgraded before the order was kept: iceolite, cerami, iridium). Null if none.
    @Nullable
    public static Text stars(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (data == null || ALL.stream().noneMatch(upgrade -> upgrade.isUpgraded(stack))) {
            return null;
        }
        List<SmithingUpgrade> families = new ArrayList<>();
        for (String name : data.copyNbt().getString(ORDER, "").split(",")) {
            STAR_COLORS.keySet().stream().filter(family -> family.name.equals(name)).findFirst().ifPresent(families::add);
        }
        STAR_COLORS.keySet().stream().sorted(Comparator.comparingInt(ALL::indexOf)).filter(family -> !families.contains(family)).forEach(families::add);
        MutableText stars = Text.empty();
        for (SmithingUpgrade family : families) {
            long count = ALL.stream().filter(upgrade -> upgrade.family() == family && upgrade.isUpgraded(stack)).count();
            stars.append(Text.literal("✪".repeat((int) count)).styled(style -> style.withColor(STAR_COLORS.get(family))));
        }
        return stars;
    }

    private String mark() {
        return "structuresexpanded:" + name;
    }

    // What reads this item's modifiers for 'slot' (worn / held: an EquipmentSlot; tooltip: its AttributeModifierSlot), wrapped once per upgrade it has.
    public static <T> T wrap(ItemStack stack, Object slot, T reader) {
        Object wrapped = reader;
        for (SmithingUpgrade upgrade : ALL) {
            EquipmentSlot counts = upgrade.slotOf.apply(stack);
            if (counts != null && (slot == counts || slot == AttributeModifierSlot.forEquipmentSlot(counts)) && upgrade.isUpgraded(stack)) {
                double total = ALL.stream().filter(other -> other.attribute.equals(upgrade.attribute) && other.isUpgraded(stack)).mapToDouble(other -> other.amount).sum();
                wrapped = new Bump(wrapped, counts, upgrade, total);
            }
        }
        @SuppressWarnings("unchecked")
        T result = (T) wrapped;
        return result;
    }

    // After the item's modifiers: an item that had no modifier of its own for the attribute gets the bonus as its own line.
    public static void finish(Object reader) {
        while (reader instanceof Bump bump) {
            if (!bump.done) {
                bump.done = true;
                bump.pass(bump.upgrade.attribute, new EntityAttributeModifier(Structuresexpanded.id(bump.upgrade.name + "_" + bump.slot.getName()), bump.upgrade.amount,
                        EntityAttributeModifier.Operation.ADD_VALUE), new Shown(AttributeModifiersComponent.Display.getDefault(), null, bump.upgrade.color()));
            }
            reader = bump.reader;
        }
    }

    // Both kinds of reader: BiConsumer (worn) and TriConsumer (tooltip); the first plain modifier for the attribute comes through raised.
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static final class Bump implements BiConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier>,
            TriConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier, AttributeModifiersComponent.Display> {
        private final Object reader;
        private final EquipmentSlot slot;
        private final SmithingUpgrade upgrade;
        private final double total; // every upgrade of this attribute on the item (I + II)
        private boolean done;

        Bump(Object reader, EquipmentSlot slot, SmithingUpgrade upgrade, double total) {
            this.reader = reader;
            this.slot = slot;
            this.upgrade = upgrade;
            this.total = total;
        }

        @Override
        public void accept(RegistryEntry<EntityAttribute> attribute, EntityAttributeModifier modifier) {
            accept(attribute, modifier, AttributeModifiersComponent.Display.getDefault());
        }

        @Override
        public void accept(RegistryEntry<EntityAttribute> attribute, EntityAttributeModifier modifier, AttributeModifiersComponent.Display display) {
            if (!done && attribute.equals(upgrade.attribute) && modifier.operation() == EntityAttributeModifier.Operation.ADD_VALUE) {
                done = true;
                boolean own = modifier.value() != 0; // leather's toughness is a hidden 0: then the line is all upgrade, coloured whole
                modifier = new EntityAttributeModifier(modifier.id(), modifier.value() + upgrade.amount, modifier.operation());
                if (!(display instanceof Shown)) { // the first (outermost) bump names the whole bonus
                    display = new Shown(display, !own ? null : Text.literal(" (+" + AttributeModifiersComponent.DECIMAL_FORMAT.format(total) + " ").append(Text.translatable(attribute.value().getTranslationKey())).append(")"), upgrade.color());
                }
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

    // A modifier's tooltip line with the upgrade's colour: the bonus after a raised line, or the whole line when it is all upgrade.
    private record Shown(AttributeModifiersComponent.Display inner, @Nullable Text suffix, int color) implements AttributeModifiersComponent.Display {
        @java.lang.Override // Display has its own Override
        public Type getType() {
            return inner.getType();
        }

        @java.lang.Override // Display has its own Override
        public void addTooltip(Consumer<Text> consumer, @Nullable PlayerEntity player, RegistryEntry<EntityAttribute> attribute, EntityAttributeModifier modifier) {
            inner.addTooltip(line -> consumer.accept(suffix == null ? line.copy().withColor(color) : line.copy().append(suffix.copy().withColor(color))), player, attribute, modifier);
        }
    }

    private int color() {
        return STAR_COLORS.get(family());
    }

    // Shown like the netherite upgrade: the item is a Smithing Template, the line under it says which.
    private static final class Template extends SmithingTemplateItem {

        private final Text title, appliesTo, material;
        private static final Text APPLIES_TO = Text.translatable("item.minecraft.smithing_template.applies_to").formatted(Formatting.GRAY);
        private static final Text INGREDIENTS = Text.translatable("item.minecraft.smithing_template.ingredients").formatted(Formatting.GRAY);

        Template(String id, String material, List<String> baseIcons, String materialIcon, Settings settings) {
            this(id, Text.translatable("item.structuresexpanded." + id + ".applies_to").formatted(Formatting.BLUE),
                    Text.translatable("item.structuresexpanded." + material).formatted(Formatting.BLUE), baseIcons, materialIcon, settings);
        }

        private Template(String id, Text appliesTo, Text material, List<String> baseIcons, String materialIcon, Settings settings) {
            super(appliesTo, material, Text.translatable("item.structuresexpanded." + id + ".base_slot_description"),
                    Text.translatable("item.structuresexpanded." + id + ".additions_slot_description"),
                    baseIcons.stream().map(icon -> Identifier.ofVanilla("container/slot/" + icon)).toList(),
                    List.of(Identifier.ofVanilla("container/slot/" + materialIcon)), settings);
            this.title = Text.translatable("item.structuresexpanded." + id + ".title").formatted(Formatting.GRAY);
            this.appliesTo = appliesTo;
            this.material = material;
        }

        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, TooltipDisplayComponent displayComponent, Consumer<Text> textConsumer, TooltipType type) {
            textConsumer.accept(title);
            textConsumer.accept(ScreenTexts.EMPTY);
            textConsumer.accept(APPLIES_TO);
            textConsumer.accept(ScreenTexts.space().append(appliesTo));
            textConsumer.accept(INGREDIENTS);
            textConsumer.accept(ScreenTexts.space().append(material));
        }
    }
}
