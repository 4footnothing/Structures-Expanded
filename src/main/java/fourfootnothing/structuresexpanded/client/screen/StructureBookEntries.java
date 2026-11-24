package fourfootnothing.structuresexpanded.client.screen;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

import java.util.List;

// What the Book of Structures lists: name, icon, structure id (its biomes and Y levels are read from that structure's file), loot and mobs.
// One entry per kind of structure: variants (balloons, rafts, boats) share one, tents get one per biome, fallen logs aren't listed.
// Loot only says Chests, Barrels, Mob Drops, Trading or None, then any special items; mobs only the mob, plus (Boss) for a boss.
class StructureBookEntries {

    record Entry(String name, Item icon, String id, String loot, String mobs) {
    }

    private static final String NONE = "None";
    private static final String CHESTS = "Chests";
    private static final String BARRELS = "Barrels";
    private static final String BOTH = "Chests, Barrels";

    static final List<Entry> UNDERGROUND = List.of(
            new Entry("Bogged Dungeon", Items.BOGGED_SPAWN_EGG, "dungeon/dungeon_bogged", BARRELS, "Bogged"),
            new Entry("Guardian Dungeon", Items.GUARDIAN_SPAWN_EGG, "dungeon/dungeon_guardian", NONE, "Guardians"),
            new Entry("Husk Dungeon", Items.HUSK_SPAWN_EGG, "dungeon/dungeon_husk", BARRELS, "Husks"),
            new Entry("Magma Cube Dungeon", Items.MAGMA_CUBE_SPAWN_EGG, "dungeon/dungeon_magma_cube", NONE, "Magma Cubes"),
            new Entry("Silverfish Dungeon", Items.SILVERFISH_SPAWN_EGG, "dungeon/dungeon_silverfish", BARRELS, "Silverfish"),
            new Entry("Skeleton Dungeon", Items.SKELETON_SPAWN_EGG, "dungeon/dungeon_skeleton", NONE, "Skeletons"),
            new Entry("Slime Dungeon", Items.SLIME_SPAWN_EGG, "dungeon/dungeon_slime", BARRELS, "Slimes"),
            new Entry("Spider Dungeon", Items.SPIDER_SPAWN_EGG, "dungeon/dungeon_spider", NONE, "Spiders"),
            new Entry("Stray Dungeon", Items.STRAY_SPAWN_EGG, "dungeon/dungeon_stray", BARRELS, "Strays"));

    static final List<Entry> MONUMENTS = List.of(
            new Entry("Copper Temple", Items.OXIDIZED_COPPER, "copper_temple", "Chests, Barrels, Mob Drops, The Bow Of Copperca, Copperca's Armour, Degradation Arrows, Copper Helmet, The Potion Of Copperca", "Copperca (Boss), Skeletons"),
            new Entry("Ice Spire", Items.PACKED_ICE, "ice_spire", "Mob Drops, Snow Piercer, Iceolite, Iceolite Upgrade, Frostspark III Book, Featherweight Book, Frost Walker II Book", "The Illusioner (Boss), Illusioner's Cult Evokers, Strays, Vindicators"));

    static final List<Entry> OUTPOSTS = List.of(
            new Entry("Illager Camp", Items.CROSSBOW, "outpost/illager_camp", "Chests, Barrels, Mob Drops, Trading, The Blade of Alexnoseder, Deflection Book, Blast Protection V Book", "Alexnoseder The Great (Boss), Raverphalas (Boss), Pillagers, Vindicators, Allays, Slimes, Donkeys, Villagers, Wandering Traders"),
            new Entry("Villager Compound", Items.IRON_BLOCK, "outpost/villager_compound", "Chests, Barrels, Mob Drops, Trading, Harold's Hoe, Protection V Book", "Golem (Boss), Harold, Villagers, Pigs, Horses"),
            new Entry("Husks Hold", Items.SANDSTONE, "outpost/husks_hold", "Chests, Indiana's Iron", "Husks"),
            new Entry("Mushroom House", Items.RED_MUSHROOM_BLOCK, "outpost/mushroom_house", "Chests, Barrels, Mushroom Mover", "Mushroom Movers"),
            new Entry("Graveyard", Items.SKELETON_SKULL, "outpost/graveyard", "Chests (one per grave, opened by killing its dead)", "Zombies, Skeletons"),
            new Entry("Lone Grave", Items.ZOMBIE_HEAD, "grave/lone_grave", "Chest (opened by killing its dead)", "Zombie or Skeleton"),
            new Entry("Witches Tree", Items.CAULDRON, "outpost/witches_tree", "Chests, Barrels, Mob Drops, Speed, God, Giants Strength, Obsidian, Fertilizer Book", "Witches"),
            new Entry("Nether Cage", Items.NETHER_BRICKS, "outpost/nether_cage", "Chests, Mob Drops, Pigticus's Axe, Fire Protection V Book", "Porky (Boss), Piggy (Boss), Pigspeare (Boss), Pigticus (Boss), Blazes, Magma Cubes"),
            new Entry("Skeleton Skull", Items.SKELETON_SKULL, "outpost/skeleton_skull", NONE, "Skeletons"));

    static final List<Entry> CITIES = List.of(
            new Entry("Plains City", Items.BELL, "villager_city/plains", "Chests, Trading", "Villagers, Iron Golems, Cats"),
            new Entry("Desert City", Items.CUT_SANDSTONE, "villager_city/desert", "Chests, Trading", "Villagers, Iron Golems, Cats"),
            new Entry("Savanna City", Items.ACACIA_PLANKS, "villager_city/savanna", "Chests, Trading", "Villagers, Iron Golems, Cats"),
            new Entry("Snowy City", Items.SNOW_BLOCK, "villager_city/snowy", "Chests, Trading", "Villagers, Iron Golems, Cats"),
            new Entry("Taiga City", Items.SPRUCE_PLANKS, "villager_city/taiga", "Chests, Trading", "Villagers, Iron Golems, Cats"));

    static final List<Entry> NATURES_FOLLOWERS = List.of(
            new Entry("Glow Berry House", Items.GLOW_BERRIES, "natures_followers/natures_followers_glow_berry", "Chests, Barrels, Mob Drops, Glow Berry Helmet, Follower's Sword, Iridium, Iridium Upgrade, Fertilizer Book, Nature's Wrath Book, Support Book", "Glow Berry Followers"),
            new Entry("Apple House", Items.APPLE, "natures_followers/natures_followers_apple", "Barrels, Mob Drops, Enchanted Golden Apple, Apple Helmet, Follower's Sword, Iridium, Iridium Upgrade, Fertilizer Book, Nature's Wrath Book, Support Book", "Apple Followers"));

    static final List<Entry> HOMES = List.of(
            new Entry("Cleric's Home", Items.BREWING_STAND, "home/clerics_home", "Chests, Barrels, Trading", "Swamp Clerics"),
            new Entry("Farmer's Home", Items.HAY_BLOCK, "home/farmers_home", "Barrels, Trading", "Farmer"),
            new Entry("Fisherman's Home", Items.FISHING_ROD, "home/fishermans_home", "Chests, Barrels, Trading", "Fisherman"),
            new Entry("Weaponsmith's Home", Items.GRINDSTONE, "home/weaponsmiths_home", "Barrels, Trading", "Weaponsmiths, Iron Golems"));

    static final List<Entry> TOWERS = List.of(
            new Entry("Plains Tower", Items.STONE_BRICKS, "tower/plains_tower", BOTH, NONE),
            new Entry("Snow Tower", Items.SNOW_BLOCK, "tower/snow_tower", "Barrels, Mob Drops, Iceolite, Iceolite Upgrade, Ice Spire Locator, Frostspark III Book, Featherweight Book", "The Illusioner's Pupil (Boss)"),
            new Entry("Docking Tower", Items.ANVIL, "tower/docking_tower", BARRELS, NONE),
            new Entry("Nether Spire", Items.NETHER_BRICKS, "tower/nether_spire", CHESTS, "Piglins, Piglin Brutes"));

    static final List<Entry> WATCHTOWERS = List.of(
            new Entry("Oak Watchtower", Items.OAK_LOG, "watchtower/watchtower_oak", CHESTS, NONE),
            new Entry("Spruce Watchtower", Items.SPRUCE_LOG, "watchtower/watchtower_spruce", CHESTS, NONE));

    static final List<Entry> TENTS = List.of(
            new Entry("Plains Tent", Items.WHITE_WOOL, "tent/tent_plains", BOTH, "Wolves, Bees"),
            new Entry("Cherry Tent", Items.PINK_WOOL, "tent/tent_cherry", CHESTS, "Bees"),
            new Entry("Desert Tent", Items.YELLOW_WOOL, "tent/tent_desert", BOTH, "Camels, Cows"),
            new Entry("Ice Tent", Items.LIGHT_BLUE_WOOL, "tent/tent_ice", BOTH, "Wolves"),
            new Entry("Jungle Tent", Items.GREEN_WOOL, "tent/tent_jungle", CHESTS, "Parrots"),
            new Entry("Mesa Tent", Items.ORANGE_WOOL, "tent/tent_mesa", CHESTS, "Llamas"));

    static final List<Entry> RUINS = List.of(
            new Entry("Copper Temple Ruins", Items.WEATHERED_COPPER, "ruin/copper_temple_ruin", NONE, NONE),
            new Entry("Beach Ruins", Items.SAND, "ruin/ruin_beach", CHESTS, NONE),
            new Entry("Desert Ruins", Items.CHISELED_SANDSTONE, "ruin/ruin_desert", "Chests, Cerami, Cerami Upgrade", NONE),
            new Entry("Jungle Ruins", Items.MOSSY_COBBLESTONE, "ruin/ruin_jungle", CHESTS, NONE),
            new Entry("Mesa Ruins", Items.TERRACOTTA, "ruin/ruin_mesa", "Chests, Cerami", NONE),
            new Entry("Plains Ruins", Items.COBBLESTONE, "ruin/ruin_plains", BOTH, NONE),
            new Entry("Taiga Ruins", Items.COBBLED_DEEPSLATE, "ruin/ruin_taiga", BOTH, NONE));

    static final List<Entry> WELLS = List.of(
            new Entry("Plains Well", Items.WATER_BUCKET, "well/well_plains", NONE, NONE),
            new Entry("Jungle Well", Items.WATER_BUCKET, "well/well_jungle", NONE, NONE),
            new Entry("Savannah Well", Items.WATER_BUCKET, "well/well_savannah", NONE, NONE),
            new Entry("Snow Well", Items.WATER_BUCKET, "well/well_snow", NONE, NONE),
            new Entry("Taiga Well", Items.WATER_BUCKET, "well/well_tiaga", NONE, NONE));

    static final List<Entry> AIR = List.of(
            new Entry("Hot Air Balloons", Items.RED_WOOL, "hot_air_balloon", BOTH, NONE),
            new Entry("Balloon Parade", Items.FIREWORK_ROCKET, "balloon_parade", BOTH, NONE),
            new Entry("Illager Airship", Items.TNT, "illager_airship", "Chests, Barrels, Mob Drops, Deflection Book, Feather Falling VI Book, Illager Camp Locator", "Illagossa (Boss), Vindicators, Pillagers, Donkeys"),
            new Entry("Trading Airship", Items.EMERALD, "trading_airship", "Chests, Barrels, Mob Drops, Trading, Negotiator, Locator Books, Iceolite", "Lancaster (Boss), Villagers, Iron Golems, Trader Llamas"));

    static final List<Entry> WATER = List.of(
            new Entry("Rafts", Items.OAK_PLANKS, "raft/raft", "Chests, Barrels, Trading", "Villagers, Bees"),
            new Entry("Trading Boats", Items.OAK_BOAT, "trading_boat/trading_boat", "Chests, Barrels, Trading", "Villagers"));
}
