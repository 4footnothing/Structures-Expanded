package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.ToolMaterial;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

// Mushroom Mover (Mushroom House barrel), Nature's Sword (Nature's Followers) and Indiana's Iron (Husks Hold chest): items of their own
// with a wooden sword's / iron pickaxe's stats and their own textures. Their templates (built in vanilla) hold the vanilla tool with its
// name: placing the container swaps it for ours, components kept (StructureTemplateMixin).
public final class UniqueWeapons {

    private static final RegistryKey<Item> MUSHROOM_MOVER_KEY = key("mushroom_mover"), NATURES_SWORD_KEY = key("natures_sword"), INDIANAS_IRON_KEY = key("indianas_iron");
    public static final Item MUSHROOM_MOVER = new Item(quiet(MUSHROOM_MOVER_KEY).sword(ToolMaterial.WOOD, 3.0F, -2.4F));
    public static final Item NATURES_SWORD = new Item(quiet(NATURES_SWORD_KEY).sword(ToolMaterial.WOOD, 3.0F, -2.4F)) {
        @Override
        public Text getName(ItemStack stack) {
            return super.getName(stack).copy().formatted(Formatting.GREEN); // its own style beats the enchanted aqua
        }
    };
    public static final Item INDIANAS_IRON = new Item(quiet(INDIANAS_IRON_KEY).pickaxe(ToolMaterial.IRON, 1.0F, -2.8F));
    public static final List<Item> ALL = List.of(MUSHROOM_MOVER, NATURES_SWORD, INDIANAS_IRON); // the creative tab shows them as found, not bare

    private UniqueWeapons() {
    }

    // No glint for their own enchantments (QuietGlint).
    private static Item.Settings quiet(RegistryKey<Item> key) {
        return new Item.Settings().registryKey(key).component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
    }

    private static RegistryKey<Item> key(String name) {
        return RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id(name));
    }

    public static void register() {
        Registry.register(Registries.ITEM, MUSHROOM_MOVER_KEY, MUSHROOM_MOVER);
        Registry.register(Registries.ITEM, NATURES_SWORD_KEY, NATURES_SWORD);
        Registry.register(Registries.ITEM, INDIANAS_IRON_KEY, INDIANAS_IRON);
    }

    // A placed template container's vanilla Mushroom Mover / Indiana's Iron becomes ours, its Copper Helmet a Copper Guard Helmet (one with a loot table is left alone: reading it would roll the loot).
    public static void swap(LootableContainerBlockEntity container) {
        if (container.getLootTable() != null) {
            return;
        }
        for (int slot = 0; slot < container.size(); slot++) {
            ItemStack stack = container.getStack(slot);
            String name = stack.getName().getString();
            Item ours = stack.isOf(Items.WOODEN_SWORD) && name.equals("Mushroom Mover") ? MUSHROOM_MOVER
                    : stack.isOf(Items.IRON_PICKAXE) && name.equals("Indiana's Iron") ? INDIANAS_IRON : null;
            if (ours != null) {
                container.setStack(slot, stack.copyComponentsToNewStack(ours, stack.getCount()));
            } else if (stack.isOf(Items.PLAYER_HEAD) && name.equals("Copper Helmet")) {
                container.setStack(slot, CopperGuard.helmet(stack)); // the Copper Temple's
            }
        }
    }
}
