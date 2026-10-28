package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.jukebox.JukeboxSong;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Rarity;

import java.util.List;

// Music discs music_disc_<name> playing jukebox song <name> (data/structuresexpanded/jukebox_song); the note block tunes are client/DiscTunes.
// All use vanilla's disc 13 look for now.
public class MusicDiscs {

    private static final List<String> SONGS = List.of("thick_ice", "safety", "retreating_army", "marching_army");

    public static RegistryKey<JukeboxSong> song(String name) {
        return RegistryKey.of(RegistryKeys.JUKEBOX_SONG, Structuresexpanded.id(name));
    }

    public static void register() {
        Item[] discs = SONGS.stream().map(MusicDiscs::disc).toArray(Item[]::new);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.addAfter(Items.MUSIC_DISC_PIGSTEP, discs));
    }

    private static Item disc(String name) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("music_disc_" + name));
        return Registry.register(Registries.ITEM, key, new Item(new Item.Settings().registryKey(key).maxCount(1).rarity(Rarity.UNCOMMON).jukeboxPlayable(song(name))));
    }
}
