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

// The Book of Utility: crafted from a crafting table, a book and a brewing stand (not locked). Using it opens
// client/screen/UtilityBookScreen (every custom recipe and brew, drops, what special items do); nothing happens on the server.
public class UtilityBook {

    public static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("book_of_utility"));
    public static final Item ITEM = new Item(new Item.Settings().registryKey(KEY).maxCount(1).rarity(Rarity.UNCOMMON));

    public static void register() {
        Registry.register(Registries.ITEM, KEY, ITEM);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.addAfter(BookOfIllagers.ITEM, ITEM));
    }
}
