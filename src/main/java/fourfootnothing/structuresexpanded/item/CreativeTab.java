package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.backport.Backports;
import fourfootnothing.structuresexpanded.mixin.item.ItemGroupAccessor;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.impl.itemgroup.FabricItemGroupImpl;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;

import java.util.List;

// The Structures Expanded creative tab (copper ingot): every item of ours, our enchantments' books and our potions, plus the boss weapons and
// other component-made items (client: StructuresExpandedClient adds ExplorationBookInfo's). It sits beside Spawn Eggs (ItemGroupsMixin).
public final class CreativeTab {

    public static final RegistryKey<ItemGroup> KEY = RegistryKey.of(RegistryKeys.ITEM_GROUP, Structuresexpanded.id("structuresexpanded"));
    private static final List<Item> POTION_ITEMS = List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION, Items.TIPPED_ARROW);
    private static final int BESIDE_SPAWN_EGGS = 5; // bottom row: Tools, Combat, Food, Ingredients, Spawn Eggs, then this

    private CreativeTab() {
    }

    public static void register() {
        Registry.register(Registries.ITEM_GROUP, KEY, FabricItemGroup.builder()
                .displayName(Text.translatable("itemGroup.structuresexpanded"))
                .icon(() -> new ItemStack(Items.COPPER_INGOT))
                .entries((context, entries) -> {
                    Registries.ITEM.streamEntries()
                            .filter(item -> item.registryKey().getValue().getNamespace().equals(Structuresexpanded.MOD_ID) && item.value() != ThrownAxe.ITEM && !UniqueWeapons.ALL.contains(item.value()))
                            .forEach(item -> entries.add(item.value()));
                    entries.add(Backports.PARCHED_SPAWN_EGG);
                    entries.add(Backports.CAMEL_HUSK_SPAWN_EGG);
                    context.lookup().getOrThrow(RegistryKeys.ENCHANTMENT).streamEntries()
                            .filter(enchantment -> enchantment.registryKey().getValue().getNamespace().equals(Structuresexpanded.MOD_ID))
                            .forEach(enchantment -> {
                                for (int level = 1; level <= enchantment.value().getMaxLevel(); level++) {
                                    entries.add(EnchantmentHelper.getEnchantedBookWith(new EnchantmentLevelEntry(enchantment, level)));
                                }
                            });
                    for (Item item : POTION_ITEMS) {
                        Registries.POTION.streamEntries().filter(potion -> potion.registryKey().getValue().getNamespace().equals(Structuresexpanded.MOD_ID))
                                .forEach(potion -> {
                                    ItemStack stack = new ItemStack(item);
                                    stack.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(potion));
                                    entries.add(stack);
                                });
                    }
                })
                .build());
    }

    // After Fabric pages the tabs (each time the creative tabs are rebuilt): beside Spawn Eggs on the first page, unless the Operator
    // Utilities tab shows there (then Fabric's page 2).
    public static void place() {
        if (Registries.ITEM_GROUP.getValueOrThrow(ItemGroups.OPERATOR).shouldDisplay()) {
            return;
        }
        ItemGroup group = Registries.ITEM_GROUP.getValueOrThrow(KEY);
        ((ItemGroupAccessor) group).structuresexpanded$setRow(ItemGroup.Row.BOTTOM);
        ((ItemGroupAccessor) group).structuresexpanded$setColumn(BESIDE_SPAWN_EGGS);
        ((FabricItemGroupImpl) group).fabric_setPage(0);
    }
}
