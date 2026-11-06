package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Rarity;

// The Book of Factions (id book_of_illagers): crafted from a book and 4 wooden swords; the Factions advancement unlocks the recipe and
// gives one (loot_table/reward/book_of_factions).
// Using it opens the illager guide (client/BookOfIllagersScreen); the item itself does nothing on the server.
public class BookOfIllagers {

    public static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("book_of_illagers"));
    public static final Item ITEM = new Item(new Item.Settings().registryKey(KEY).maxCount(1).rarity(Rarity.UNCOMMON));

    public static void register() {
        Registry.register(Registries.ITEM, KEY, ITEM);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(ITEM));
    }
}
