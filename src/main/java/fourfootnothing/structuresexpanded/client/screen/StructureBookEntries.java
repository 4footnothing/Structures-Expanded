package fourfootnothing.structuresexpanded.client.screen;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

import java.util.List;

// What the Book of Structures lists: name, icon, structure id (its biomes are read from that structure's file), loot and mobs. One entry
// per kind of structure: variants (balloons, rafts, boats) share one, tents get one per biome, fallen logs aren't listed.
class StructureBookEntries {

    record Entry(String name, Item icon, String id, String loot, String mobs) {
    }

    private static final String NONE = "None";
    private static final String CHESTS = "Hand-filled chests";
    private static final String BARRELS = "Hand-filled barrels";
    private static final String STOCKED = "Hand-filled chests and barrels";
    private static final String OWN_TABLE = "A chest with its own loot table";

    static final List<Entry> UNDERGROUND = List.of(
            new Entry("Bogged Dungeon", Items.BOGGED_SPAWN_EGG, "dungeon/dungeon_bogged", BARRELS, "Bogged and their spawner"),
            new Entry("Guardian Dungeon", Items.GUARDIAN_SPAWN_EGG, "dungeon/dungeon_guardian", NONE, "A guardian and its spawner"),
            new Entry("Husk Dungeon", Items.HUSK_SPAWN_EGG, "dungeon/dungeon_husk", BARRELS, "Husks and their spawner"),
            new Entry("Magma Cube Dungeon", Items.MAGMA_CUBE_SPAWN_EGG, "dungeon/dungeon_magma_cube", NONE, "A magma cube and its spawner"),
            new Entry("Silverfish Dungeon", Items.SILVERFISH_SPAWN_EGG, "dungeon/dungeon_silverfish", BARRELS, "Silverfish and their spawner"),
            new Entry("Skeleton Dungeon", Items.SKELETON_SPAWN_EGG, "dungeon/dungeon_skeleton", NONE, "Skeletons and their spawner"),
            new Entry("Slime Dungeon", Items.SLIME_SPAWN_EGG, "dungeon/dungeon_slime", BARRELS, "Slimes and their spawner"),
            new Entry("Spider Dungeon", Items.SPIDER_SPAWN_EGG, "dungeon/dungeon_spider", NONE, "Spiders and their spawner"),
            new Entry("Stray Dungeon", Items.STRAY_SPAWN_EGG, "dungeon/dungeon_stray", BARRELS, "Strays and their spawner"));

    static final List<Entry> GROUND = List.of(
            new Entry("Copper Temple", Items.OXIDIZED_COPPER, "copper_temple", "Chests and barrels of copper, the Copper Helmet and The Potion Of Copperca", "Copperca (boss) and skeletons"),
            new Entry("Copper Temple Ruins", Items.WEATHERED_COPPER, "ruin/copper_temple_ruin", NONE, NONE),
            new Entry("Illager Camp", Items.CROSSBOW, "outpost/illager_camp", STOCKED, "Alexnoseder The Great and Raverphalas (bosses), pillagers and vindicators"),
            new Entry("Villager Compound", Items.IRON_BLOCK, "outpost/villager_compound", "Chests, barrels and dispensers. Harold sells Harold's Hoe", "Golem (boss), Harold and villagers"),
            new Entry("Husks Hold", Items.SANDSTONE, "outpost/husks_hold", "Hand-filled chests with Indiana's Iron", "Husks"),
            new Entry("Mushroom House", Items.RED_MUSHROOM_BLOCK, "outpost/mushroom_house", "Barrels and chests with the Mushroom Mover", "Zombies with the Mushroom Mover"),
            new Entry("Witches Tree", Items.CAULDRON, "outpost/witches_tree", "A barrel and chests of potions, with its four custom potions", "Witches, which drop Fertilizer books here"),
            new Entry("Glow Berry House", Items.GLOW_BERRIES, "natures_followers/natures_followers_glow_berry", "Its own loot tables, with sherds and glow berries", "Glow Berry Followers (special zombies)"),
            new Entry("Nether Cage", Items.NETHER_BRICKS, "outpost/nether_cage", "Four chests, locked until the piglins die", "Porky, Piggy, Pigspeare and Pigticus (bosses), blazes and magma cubes"),
            new Entry("Skeleton Skull", Items.SKELETON_SKULL, "outpost/skeleton_skull", NONE, "Skeletons"),
            new Entry("Plains Tower", Items.STONE_BRICKS, "tower/tower_plains", "Chests, barrels and chiseled bookshelves", NONE),
            new Entry("Snow Tower", Items.SNOW_BLOCK, "tower/tower_snow", "Barrels and chiseled bookshelves", "The Illusioner's Pupil (boss)"),
            new Entry("Dock Tower", Items.ANVIL, "tower/tower_dock", BARRELS, NONE),
            new Entry("Oak Watchtower", Items.OAK_LOG, "watchtower/watchtower_oak", OWN_TABLE, NONE),
            new Entry("Spruce Watchtower", Items.SPRUCE_LOG, "watchtower/watchtower_spruce", OWN_TABLE, NONE),
            new Entry("Plains Tent", Items.WHITE_WOOL, "tent/tent_plains", "Chests, barrels and smokers", "Wolves and bees"),
            new Entry("Cherry Tent", Items.PINK_WOOL, "tent/tent_cherry", CHESTS, "Bees"),
            new Entry("Desert Tent", Items.YELLOW_WOOL, "tent/tent_desert", STOCKED, "A camel and a cow"),
            new Entry("Ice Tent", Items.LIGHT_BLUE_WOOL, "tent/tent_ice", STOCKED, "Wolves"),
            new Entry("Jungle Tent", Items.GREEN_WOOL, "tent/tent_jungle", CHESTS, "Parrots"),
            new Entry("Mesa Tent", Items.ORANGE_WOOL, "tent/tent_mesa", CHESTS, "A llama"),
            new Entry("Beach Ruins", Items.SAND, "ruin/ruin_beach", OWN_TABLE, NONE),
            new Entry("Desert Ruins", Items.CHISELED_SANDSTONE, "ruin/ruin_desert", "Chests with their own loot tables, with sherds", NONE),
            new Entry("Jungle Ruins", Items.MOSSY_COBBLESTONE, "ruin/ruin_jungle", OWN_TABLE, NONE),
            new Entry("Mesa Ruins", Items.TERRACOTTA, "ruin/ruin_mesa", OWN_TABLE, NONE),
            new Entry("Plains Ruins", Items.COBBLESTONE, "ruin/ruin_plains", "A chest with its own loot table, and barrels", NONE),
            new Entry("Taiga Ruins", Items.COBBLED_DEEPSLATE, "ruin/ruin_taiga", "A chest with its own loot table, and barrels", NONE),
            new Entry("Plains Well", Items.WATER_BUCKET, "well/well_plains", NONE, NONE),
            new Entry("Jungle Well", Items.WATER_BUCKET, "well/well_jungle", NONE, NONE),
            new Entry("Savannah Well", Items.WATER_BUCKET, "well/well_savannah", NONE, NONE),
            new Entry("Snow Well", Items.WATER_BUCKET, "well/well_snow", NONE, NONE),
            new Entry("Taiga Well", Items.WATER_BUCKET, "well/well_tiaga", NONE, NONE));

    static final List<Entry> AIR = List.of(
            new Entry("Hot Air Balloons", Items.RED_WOOL, "hot_air_balloon", "Some carry chests and barrels", NONE),
            new Entry("Balloon Parade", Items.FIREWORK_ROCKET, "balloon_parade", "Some balloons carry chests and barrels", NONE),
            new Entry("Illager Airship", Items.TNT, "illager_airship", STOCKED, "Illagossa (boss), vindicators and pillagers"),
            new Entry("Trading Airship", Items.EMERALD, "trading_airship", "Hand-filled chests and barrels, which open as you trade with Lancaster", "Lancaster (boss), villagers, iron golems and trader llamas"));

    static final List<Entry> WATER = List.of(
            new Entry("Rafts", Items.OAK_PLANKS, "raft/raft", STOCKED, "Villagers and bees"),
            new Entry("Trading Boats", Items.OAK_BOAT, "trading_boat/trading_boat", STOCKED, "Villagers"));
}
