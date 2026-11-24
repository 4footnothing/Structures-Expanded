package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.underground.MinerZombies;
import fourfootnothing.structuresexpanded.underground.MiningMobs;
import fourfootnothing.structuresexpanded.underground.RedHusks;
import fourfootnothing.structuresexpanded.underground.TntMiners;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

// Spawn eggs for our own mobs (not the bosses, which are vanilla mobs with a tag), next to the vanilla mob each is built on.
// Textures: claude-notes/gen_spawn_eggs_nov24.js.
public class SpawnEggs {

    public static final Item MINER_ZOMBIE = egg("miner_zombie", MinerZombies.TYPE);
    public static final Item TNT_MINER_ZOMBIE = egg("tnt_miner_zombie", TntMiners.TYPE);
    public static final Item MINESHAFT_ZOMBIE = egg("mineshaft_zombie", MiningMobs.ZOMBIE);
    public static final Item MINESHAFT_SKELETON = egg("mineshaft_skeleton", MiningMobs.SKELETON);
    public static final Item RED_HUSK = egg("red_husk", RedHusks.TYPE);

    private static Item egg(String mob, EntityType<? extends MobEntity> type) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id(mob + "_spawn_egg"));
        return Registry.register(Registries.ITEM, key, new SpawnEggItem(type, new Item.Settings().registryKey(key)));
    }

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(entries -> {
            entries.addAfter(Items.HUSK_SPAWN_EGG, RED_HUSK);
            entries.addAfter(Items.SKELETON_SPAWN_EGG, MINESHAFT_SKELETON);
            entries.addAfter(Items.ZOMBIE_SPAWN_EGG, MINER_ZOMBIE, TNT_MINER_ZOMBIE, MINESHAFT_ZOMBIE);
        });
    }
}
