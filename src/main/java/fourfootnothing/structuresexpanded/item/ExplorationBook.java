package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Rarity;

// The Book of Exploration (replaced the Books of Structures, Utility and Factions on Dec 2 2026): a book in 8 paper, the recipe unlocked from
// the start (advancement/root); the Factions advancement gives one. Using it opens client/screen/ExplorationBookScreen; nothing happens on the server.
public class ExplorationBook {

    public static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("book_of_exploration"));
    public static final Item ITEM = new Item(new Item.Settings().registryKey(KEY).maxCount(1).rarity(Rarity.UNCOMMON));

    public static void register() {
        Registry.register(Registries.ITEM, KEY, ITEM);
        for (String old : new String[]{"book_of_structures", "book_of_utility", "book_of_illagers"}) {
            Registries.ITEM.addAlias(Structuresexpanded.id(old), KEY.getValue()); // the three books it replaced: old worlds' copies become this one
        }
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.addAfter(Items.WRITABLE_BOOK, ITEM));
    }
}
