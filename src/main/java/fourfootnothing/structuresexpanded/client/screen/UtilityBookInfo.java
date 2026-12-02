package fourfootnothing.structuresexpanded.client.screen;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.item.SmithingUpgrade;
import fourfootnothing.structuresexpanded.item.FreezingArrow;
import com.google.gson.JsonParser;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.StructureBossDrops;
import fourfootnothing.structuresexpanded.boss.copperca.DegradationArrows;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.enchant.LevelFiveBooks;
import fourfootnothing.structuresexpanded.enchant.QuickChargeBooks;
import fourfootnothing.structuresexpanded.enchant.Rocketry;
import fourfootnothing.structuresexpanded.item.BoostedCarrot;
import fourfootnothing.structuresexpanded.item.EndermanPearl;
import fourfootnothing.structuresexpanded.item.LongRoadCarrot;
import fourfootnothing.structuresexpanded.item.PortalPearl;
import fourfootnothing.structuresexpanded.item.Insomniac;
import fourfootnothing.structuresexpanded.potion.ModPotions;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

// The Book of Utility's Item Info pages: where each special item, potion and enchanted book comes from and what it does. Items that live
// in a template (chests, barrels, Harold's trade) are copied here as JSON for their icon and tooltip. Keep a page's text short: From and
// does together get about 12 lines.
// shortcut: these copies won't follow edits to the templates, read them from the NBT if those items start changing.
class UtilityBookInfo {

    // goesOn, notWith: enchanted books only.
    record Info(String name, List<ItemStack> icons, String from, String does, @Nullable String goesOn, @Nullable String notWith) {
        Info(String name, List<ItemStack> icons, String from, String does) {
            this(name, icons, from, does, null, null);
        }

        Info(String name, ItemStack icon, String from, String does) {
            this(name, List.of(icon), from, does);
        }
    }

    private static final String COPPER_HELMET = """
            {"id":"minecraft:player_head","components":{"minecraft:profile":{"properties":[{"name":"textures","value":\
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYzczYmEwMDYwZTM3MzE3NzA1ODM5MzcyN2M4YjM2MGU2OTE2MTAzOWM4ZmFjMTZjOTM3MGI3NWQ0MWVlZDczMiJ9fX0="}]},\
            "minecraft:custom_name":{"text":"Copper Helmet","italic":false,"bold":true,"color":"gold"},\
            "minecraft:lore":[{"text":"Used by the copper guards","color":"dark_purple"}],"minecraft:enchantments":{"minecraft:thorns":10}}}""";
    private static final String INDIANAS_IRON = """
            {"id":"minecraft:iron_pickaxe","components":{"minecraft:custom_name":{"text":"Indiana's Iron","italic":false,"color":"gray"},\
            "minecraft:lore":[{"text":"Used by the once famous adventurer to mine for treasure.","italic":false},{"text":"Improves mined rewards.","italic":false}],\
            "minecraft:enchantments":{"minecraft:vanishing_curse":1,"minecraft:fortune":5,"minecraft:efficiency":5}}}""";
    private static final String MUSHROOM_MOVER = """
            {"id":"minecraft:wooden_sword","components":{"minecraft:custom_name":{"text":"","extra":[{"text":"Mushroom","italic":false,"color":"dark_red"},\
            {"text":" ","italic":false},{"text":"Mover","italic":false,"color":"white"}]},"minecraft:rarity":"epic",\
            "minecraft:lore":[{"text":"Forged in mold and mush.","italic":false},{"text":"Keeps intruders away.","italic":false}],\
            "minecraft:enchantments":{"minecraft:vanishing_curse":1,"minecraft:knockback":10,"minecraft:unbreaking":5}}}""";
    private static final String HAROLDS_HOE = """
            {"id":"minecraft:golden_hoe","components":{"minecraft:custom_name":{"text":"Harold's Hoe","italic":false,"color":"gold"},"minecraft:rarity":"epic",\
            "minecraft:lore":[{"text":"Passed down 15 generations of farmers.","italic":false},{"text":"Grants more fruitful harvests.","italic":false}],\
            "minecraft:enchantments":{"minecraft:vanishing_curse":1,"minecraft:efficiency":5,"minecraft:fortune":5,"minecraft:unbreaking":3}}}""";

    private static final String FOLLOWER = "entities/natures_followers_glow_berry";
    private static final String APPLE_FOLLOWER = "entities/natures_followers_apple";

    static List<Info> specialItems(RegistryWrapper.WrapperLookup registries) {
        return List.of(
                new Info("The Bow Of Copperca", UtilityBookScreen.lootItem(registries, "copperca", "minecraft:bow"), "Copperca, on every kill.",
                        "Power X, Punch V and Infinity. Curse of Vanishing."),
                new Info("Copperca's Armour", Stream.of("chestplate", "leggings", "boots").map(piece -> UtilityBookScreen.lootItem(registries, "copperca", "minecraft:leather_" + piece)).toList(), "Copperca, on every kill.",
                        "A leather chestplate, leggings and boots with Unbreaking X and Thorns V."),
                new Info("Degradation Arrows", DegradationArrows.arrow(10, 1), "Copper Skeletons: 25% for 0:10 ones, 8% for 0:30 ones.",
                        "Tipped arrows that give Degradation: no mining, and gear wears down."),
                new Info("Copper Helmet", json(registries, COPPER_HELMET), "A barrel in the Copper Temple.",
                        "A head with Thorns X. Hurts whoever hits you, but gives no armour."),
                new Info("The Blade of Alexnoseder", bossItem(registries, IllagerCampBosses.ALEXNOSEDER_TAG), "Alexnoseder The Great, on every kill.",
                        "Sharpness XII, Sweeping Edge V, Knockback II and Breach IV (cuts through armour like a mace). Curse of Vanishing."),
                new Info("Pigticus's Axe", bossItem(registries, NetherCageBosses.PIGTICUS_TAG), "Pigticus, on every kill.",
                        "Looting X and Unbreaking III. Curse of Vanishing. Can't take Mending."),
                new Info("Snow Piercer", bossItem(registries, IllusionerBoss.TAG), "The Illusioner, on every kill.",
                        "A bow. Whatever it hits is frozen in ice for 1 second, taking half damage meanwhile (not while Heated Up, not bosses). Tipped arrows add their own effect. Curse of Vanishing, no Infinity."),
                new Info("Indiana's Iron", json(registries, INDIANAS_IRON), "A chest in the Husks Hold.",
                        "Fortune V and Efficiency V. Curse of Vanishing."),
                new Info("Mushroom Mover", json(registries, MUSHROOM_MOVER), "A barrel in the Mushroom House.",
                        "Knockback X and Unbreaking V. Curse of Vanishing."),
                new Info("Harold's Hoe", json(registries, HAROLDS_HOE), "Harold's trade in the Villager Compound: 10 gold blocks and 30 emerald blocks.",
                        "Efficiency V, Fortune V and Unbreaking III. Curse of Vanishing."),
                new Info("Glow Berry Helmet", UtilityBookScreen.lootItem(registries, FOLLOWER, "minecraft:leather_helmet"), "Glow Berry Followers: 1%.",
                        "While worn: a glow berry crown, Health Boost I and Regeneration I."),
                new Info("Apple Helmet", UtilityBookScreen.lootItem(registries, APPLE_FOLLOWER, "minecraft:leather_helmet"), "Apple Followers: 1%.",
                        "While worn: an apple crown, Strength I and hunger lasts twice as long."),
                new Info("Follower's Sword", UtilityBookScreen.lootItem(registries, FOLLOWER, "minecraft:wooden_sword"), "Glow Berry and Apple Followers: 0.5%.",
                        "A wooden sword with Sharpness X and Nature's Wrath."),
                new Info("Boosted Carrot", new ItemStack(BoostedCarrot.ITEM), "The Giddy Up advancement gives one and unlocks its recipe.",
                        "Feed it to a horse: +40% speed for good. Once per horse. You can eat it too, but it does nothing."),
                new Info("Enderman Pearl", new ItemStack(EndermanPearl.ITEM), "The Teleporter advancement gives one and unlocks its recipe.",
                        "Never used up and thrown 1.5x as far. Landing doesn't hurt and brings no endermites."),
                new Info("Portal Pearl", new ItemStack(PortalPearl.ITEM), "The Portal Gun advancement gives one.",
                        "Use it to go to the next dimension: Overworld, Nether, End (sneak to go back). You land on the nearest safe spot. Never used up, 5 s cooldown."),
                new Info("Long Road Carrot", new ItemStack(LongRoadCarrot.ITEM), "The Taking The Long Road advancement gives one.",
                        "Feed it to a horse: 2x health and +60% speed for good (1.5x a Boosted Carrot; it replaces one, nothing stacks on it). Once per horse; foals don't inherit it. You can eat it too, but it does nothing."),
                new Info("Rocket Man's Elytra", Rocketry.rocketManElytra(registries), "The Rocket Man advancement gives one.",
                        "An unbreakable elytra with Rocketry II: firework rockets boost you 4x as hard."),
                new Info("Insomniac", new ItemStack(Insomniac.ITEM), "The Late Nights advancement gives one and unlocks its recipe.",
                        "Eat it: no phantoms spawn on you until you die. Milk doesn't clear it."),
                new Info("Iceolite", List.of(new ItemStack(ModBlocks.ICEOLITE_ORE), new ItemStack(ModBlocks.HARDENED_ICEOLITE), new ItemStack(ModBlocks.ICEOLITE),
                        new ItemStack(ModBlocks.ICEOLITE_BLOCK)), "Ore in snowy biomes, y 0-30, veins of about 3-7. The Illusioner's Pupil: 8-12, The Illusioner: 12-48. Lancaster: 4 for an emerald.",
                        "Smelt hardened iceolite into iceolite. Makes the Ice Spire Locator, Freezing Arrows and blocks, brews Ice Walker, and trims armour deep blue."),
                new Info("Freezing Arrow", new ItemStack(FreezingArrow.ITEM), "Crafted: an arrow in a ring of 8 iceolite.",
                        "Freezes what it hits in ice for half a second (not bosses, not while Heated Up)."),
                new Info("Iceolite Upgrade", new ItemStack(SmithingUpgrade.ICEOLITE.item), "The Illusioner's Pupil and The Illusioner: 1. Copied with 7 diamonds and a hardened iceolite (makes 2).",
                        "A smithing template. With any armour piece or elytra and a hardened iceolite: +1 Armor Toughness, once per piece. Kept when diamond is upgraded to netherite."),
                new Info("Cerami", List.of(new ItemStack(ModBlocks.CERAMI_ORE), new ItemStack(ModBlocks.CERAMI)), "Ore in desert sandstone, clumps of 3-6, 1-3 a block (Fortune adds more). Husks: 0-2 (+0-1 per Looting level). Desert and Mesa Ruins chests: 0-3.",
                        "Any pickaxe mines it. Trims armour terracotta orange, and the Cerami Upgrade takes one."),
                new Info("Cerami Upgrade", new ItemStack(SmithingUpgrade.CERAMI.item), "Desert Ruins chests: 4%. Copied with 7 diamonds and a cerami (makes 2).",
                        "A smithing template. With any tool, sword or mace and a cerami: +0.2 Attack Speed, once per item. Kept when diamond is upgraded to netherite."),
                new Info("Cerami Upgrade II", new ItemStack(SmithingUpgrade.CERAMI_2.item), "Crafted: a Cerami Upgrade and a cerami in 7 diamond blocks (makes 1, can't be copied).",
                        "With a Cerami Upgraded tool, sword or mace and a cerami: another +0.2 Attack Speed, once per item."),
                new Info("Iridium", List.of(new ItemStack(ModBlocks.IRIDIUM_ORE), new ItemStack(ModBlocks.DEEPSLATE_IRIDIUM_ORE), new ItemStack(ModBlocks.IRIDIUM)),
                        "Ore in jungles and mangrove swamps, y -30 to 30, clumps of 1-3 (deepslate kind in deepslate), 1 a block (Fortune adds more). Smelts to 1.",
                        "An iron pickaxe or better mines it. Trims armour jade green, and the Iridium Upgrade takes one."),
                new Info("Iridium Upgrade", new ItemStack(SmithingUpgrade.IRIDIUM.item), "Nature's Followers houses' chests and barrels: rare (about one a house). Crafted: 2 iridium in 7 diamonds (makes 2).",
                        "A smithing template. With a sword, axe, mace or trident and an iridium: +1 Life Steal, once per item (each point heals you 10% of the damage your hits deal)."),
                new Info("Iridium Upgrade II", new ItemStack(SmithingUpgrade.IRIDIUM_2.item), "Crafted: 2 iridium in 7 diamond blocks (makes 1, can't be copied).",
                        "With an Iridium Upgraded sword, axe, mace or trident and an iridium: another +1 Life Steal, once per item."),
                new Info("Locator Books", UtilityBookScreen.recipeResult(registries, "copper_temple_locator"), "Crafted (see Crafting).",
                        "Lists the nearest structures of its kind, with coordinates and distance."));
    }

    static List<Info> potions(RegistryWrapper.WrapperLookup registries) {
        return List.of(
                new Info("Copper Cure", UtilityBookScreen.potion(ModPotions.COPPER_CURE), "Brewed (see Brewery). 0:15, 0:45 or 2:00.",
                        "Degradation can't wear down your gear, which gets a copper shimmer. Mining is still slowed."),
                new Info("Heated Up", UtilityBookScreen.potion(ModPotions.HEATED_UP), "Brewed (see Brewery). 0:15, 0:45 or 2:00.",
                        "You can't freeze, snow melts around you, and you glow with a flame on your head. Gliding leaves a fire trail."),
                new Info("Golden Touch", UtilityBookScreen.potion(ModPotions.GOLDEN_TOUCH), "Brewed (see Brewery). 0:10, 0:30 or 1:00. Mineshaft mobs' hits: 0:05.",
                        "Your armour and tools turn to gold: golden look and stats, same enchantments and names. Dropped or stored, they turn back."),
                new Info("Ice Walker", UtilityBookScreen.potion(ModPotions.ICE_WALKER), "Brewed (see Brewery). 2:00 or 4:00.",
                        "Applies Frost Walker: water under and round you freezes into frosted ice as you walk, no enchantment needed."),
                new Info("Negotiator", UtilityBookScreen.potion(ModPotions.NEGOTIATOR), "Lancaster always sells it, other wandering traders sometimes. 5:00.",
                        "Villager trades are 25% cheaper."),
                new Info("Everlasting Swiftness", UtilityBookScreen.potion(ModPotions.EVERLASTING_SPEED), "Brewed, once you have Ultra Marathon.",
                        "Speed I until you die. Milk doesn't clear it, and it doesn't widen your view."),
                new Info("Rower", UtilityBookScreen.potion(ModPotions.ROWER), "Brewed, once you have Row Row Row Your Boat.",
                        "Boats you row go 1.5x as fast until you die. Milk doesn't clear it."),
                new Info("Everlasting Swiftness II", UtilityBookScreen.potion(ModPotions.EVERLASTING_SPEED_2), "I COULD Walk 500 Miles gives one; then brewed from Everlasting Swiftness + sugar.",
                        "Speed II until you die. Milk doesn't clear it, and it doesn't widen your view."),
                new Info("Rower II", UtilityBookScreen.potion(ModPotions.ROWER_2), "Rowing Across The Channel gives one; then brewed from Rower + a diamond shovel.",
                        "Boats you row go 5x as fast until you die. Milk doesn't clear it."),
                new Info("The Potion Of Copperca", potion(registries, 6403972, "The Potion Of Copperca", "gold", """
                        {"id":"minecraft:speed","amplifier":1,"duration":6000},{"id":"minecraft:strength","amplifier":1,"duration":6000},\
                        {"id":"minecraft:absorption","amplifier":1,"duration":6000}"""), "Chests in the Copper Temple.",
                        "Speed II, Strength II and Absorption II for 5:00."),
                new Info("Speed", potion(registries, 13303754, "Speed", "aqua", """
                        {"id":"minecraft:speed","amplifier":3,"duration":600},{"id":"minecraft:weakness","amplifier":1,"duration":600}"""),
                        "The Witches Tree.", "Speed IV and Weakness II for 0:30."),
                new Info("God", potion(registries, 16693821, "God", "gold", """
                        {"id":"minecraft:speed","amplifier":4,"duration":300},{"id":"minecraft:strength","amplifier":4,"duration":300},\
                        {"id":"minecraft:glowing","amplifier":1,"duration":300},{"id":"minecraft:resistance","amplifier":3,"duration":300},\
                        {"id":"minecraft:instant_damage","amplifier":5,"duration":60}"""), "The Witches Tree.",
                        "Speed V, Strength V and Resistance IV for 0:15, but you glow and take Instant Damage VI. Only survivable in the strongest armour."),
                new Info("Giants Strength", potion(registries, 16711485, "Giants Strength", "yellow", """
                        {"id":"minecraft:strength","amplifier":4,"duration":600},{"id":"minecraft:slowness","amplifier":2,"duration":600}"""),
                        "The Witches Tree.", "Strength V and Slowness III for 0:30."),
                new Info("Obsidian", potion(registries, 1908001, "Obsidian", "dark_gray", """
                        {"id":"minecraft:fire_resistance","amplifier":3,"duration":1200},{"id":"minecraft:resistance","amplifier":5,"duration":1200},\
                        {"id":"minecraft:slowness","amplifier":2,"duration":1200}"""), "The Witches Tree.",
                        "Fire Resistance IV, Resistance VI and Slowness III for 1:00."));
    }

    static List<Info> enchantedBooks(RegistryWrapper.WrapperLookup registries) {
        String armour = "Helmets, chestplates, leggings and boots.", bows = "Bows and crossbows.";
        return List.of(
                ours(registries, "Logger", "logger", "Logger advancements. I can be crafted.", "Axes.",
                        "I-IV. Breaking a log also breaks the nearest 2 / 4 / 8 logs of trees, or the whole tree at IV. Each extra log costs 1 durability."),
                ours(registries, "Hasty", "hasty", "Mining advancements. I can be crafted.", "Pickaxes.",
                        "I-IV. Every 7,500 / 6,500 / 5,000 / 3,000 blocks mined, that pickaxe gains a level of Efficiency."),
                ours(registries, "Heavy Blow", "heavy_blow", "Sword for Hire, Squire, Knight and Unnoble Knight. I can be crafted.", "Swords.",
                        "I-IV. Every 40 / 35 / 25 / 10 hits stun the mob for 2 s: Slowness III and Weakness. A shield blocking that hit is disabled, like an axe does."),
                ours(registries, "Strip Miner", "strip_miner", "Miner zombies you kill: 1%. II: two I books on an anvil.", "Pickaxes.",
                        "I-II. A broken block also breaks the 4 behind it, the way you look. II also breaks the block under each, a tunnel to walk down."),
                ours(registries, "Rocketry", "rocketry", "Mile High Club, then crafted. II: Rocket Man, or two I books on an anvil after it.", "Elytra.",
                        "I-II. Firework rockets boost you twice as hard, II 4x."),
                ours(registries, "Takeoff", "takeoff", "Phantoms you kill: 5%, +5% per Looting level.", "Elytra.", "Use a firework rocket standing on the ground to launch the way you look and start gliding."),
                ours(registries, "Fertilizer", "fertiliser", "Witches in the Witches Tree, Glow Berry and Apple Followers: 5%, then crafted.", "Boots.",
                        "I-IV. Each new block you step on is bone mealed. I: 50%. II: always. III: a + of 5 blocks. IV: 3x3."),
                ours(registries, "Replant", "replant", "Crafted.", "Hoes.", "I-III. A broken crop plants itself again from your seeds. I: 50%. II: 75%. III: always."),
                ours(registries, "Leap", "leap", "Crafted, or the enchanting table.", "Leggings.", "I-III. You jump higher."),
                ours(registries, "Slam", "slam", "The enchanting table.", "Maces.",
                        "I-III. Left click while falling to fall 15% / 30% / 60% faster. Once per fall."),
                ours(registries, "Random Tip", "random_tip", "Crafted.", bows, "Each arrow becomes one of 8 kinds at random."),
                ours(registries, "Fireball", "fireball", "Ghasts you kill: 1%, +1% per Looting level.", bows,
                        "I-III. Fires fire charges that break no blocks: 1.5x damage, 1.2x radius a level. Crossbows load 50% / 75% slower at II / III (60% / 95% with Multishot)."),
                ours(registries, "No Gravity", "no_gravity", "Crafted. Pillagers you kill: 2%. Skeletons you kill: 0.5%. Looting adds the chance again per level.", bows, "Arrows fly straight with no drop for 10 s."),
                ours(registries, "Support", "support", "Glow Berry and Apple Followers: 0.1%.", "Chestplates.",
                        "You and every player within 10 blocks get a golden heart (back every 30 s), Regeneration I and 10% less damage."),
                ours(registries, "Poison", "poison", "Witches you kill: 2%. Bogged you kill: 1%. Looting adds the chance again per level.", "Shields.", "Blocking a melee hit gives the attacker 3 s of Poison III, then a 10 s cooldown."),
                vanilla(registries, "Thorns", Enchantments.THORNS, 3, "Vanilla.", armour + " Shields too.", "On a shield, hits back when it blocks a melee hit."),
                ours(registries, "Deflection", "deflection", "Alexnoseder The Great and Illagossa.", "Chestplates.", "Projectiles bounce off you behind a totem (all but Copperca's arrows), and it works alongside Protection."),
                ours(registries, "Resistance", "resistance", "Treasure: loot and villager trades.", armour, "+25% knockback resistance per piece. Bosses still knock you back."),
                ours(registries, "Immunity", "immunity", "The Withered (10%), The Illusioner (33%).", armour, "Harmful effects last 12.5% shorter per piece. Infinite and instant ones, and an elder guardian's Mining Fatigue, don't change."),
                ours(registries, "Strong Legs", "strong_legs", "The Mother Spider, on every kill.", "Leggings.",
                        "Nothing slows you down: soul sand, honey blocks, cobwebs, sweet berry bushes and powder snow."),
                ours(registries, "Featherweight", "featherweight", "The Illusioner's Pupil and the evoker of an Illusioner's scout party.", "Boots.", "You walk on powder snow."),
                ours(registries, "Frostspark", "frostspark", "The Illusioner's Pupil (III). Treasure: loot and villager trades.", "Boots.", "I-III. Soul Speed for snow, powder snow and every kind of ice."),
                ours(registries, "Nature's Wrath", "natures_wrath", "Glow Berry and Apple Followers: 2%.", "Swords.", "For 3 s after a hit, a target standing on nature is hurt and slowed. Heated Up ends it."),
                vanilla(registries, "Protection V", Enchantments.PROTECTION, LevelFiveBooks.LEVEL, "Golem: 1-2.", armour, "One level above vanilla's best."),
                vanilla(registries, "Fire Protection V", Enchantments.FIRE_PROTECTION, LevelFiveBooks.LEVEL, "Pigticus: 1-3.", armour, "One level above vanilla's best."),
                vanilla(registries, "Blast Protection V", Enchantments.BLAST_PROTECTION, LevelFiveBooks.LEVEL, "Raverphalas: 1-2.", armour, "One level above vanilla's best."),
                vanilla(registries, "Projectile Protection V", Enchantments.PROJECTILE_PROTECTION, LevelFiveBooks.LEVEL, "Two Projectile Protection IV books on an anvil. A level 30 enchanting table, rarely.", armour, "One level above vanilla's best."),
                vanilla(registries, "Feather Falling V", Enchantments.FEATHER_FALLING, LevelFiveBooks.LEVEL, "Two Feather Falling IV books on an anvil. A level 30 enchanting table, rarely.", "Boots.", "One level above vanilla's best."),
                vanilla(registries, "Feather Falling VI", Enchantments.FEATHER_FALLING, LevelFiveBooks.FEATHER_FALLING_SIX, "Illagossa: 1.", "Boots.", "Two levels above vanilla's best."),
                vanilla(registries, "Depth Strider IV", Enchantments.DEPTH_STRIDER, 4, "Two Depth Strider III books on an anvil, once you have Olympic Swimmer.", "Boots.", "One level above vanilla's best: 30% faster in water than III."),
                vanilla(registries, "Depth Strider V", Enchantments.DEPTH_STRIDER, 5, "The Going In For A Quick Dip advancement.", "Boots.", "Each level above III: +30% speed in water (V: +60%)."),
                vanilla(registries, "Quick Charge IV", Enchantments.QUICK_CHARGE, QuickChargeBooks.DROPPED, "Pillagers riding a ravager, killed by you: 20%, +20% per Looting level.", "Crossbows.", "One level above vanilla's best. Loads in 0.25 s."),
                vanilla(registries, "Quick Charge V", Enchantments.QUICK_CHARGE, QuickChargeBooks.MAX, "Two Quick Charge IV books on an anvil.", "Crossbows.", "Two levels above vanilla's best. Loads at once."));
    }

    private static Info ours(RegistryWrapper.WrapperLookup registries, String name, String id, String from, String goesOn, String does) {
        return enchantment(registries, name, RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id(id)), 1, from, goesOn, does);
    }

    private static Info vanilla(RegistryWrapper.WrapperLookup registries, String name, RegistryKey<Enchantment> key, int level, String from, String goesOn, String does) {
        return enchantment(registries, name, key, level, from, goesOn, does);
    }

    // What it can't go with comes from the game's own rules, so it can't fall behind the enchantment files.
    private static Info enchantment(RegistryWrapper.WrapperLookup registries, String name, RegistryKey<Enchantment> key, int level, String from, String goesOn, String does) {
        RegistryWrapper.Impl<Enchantment> all = registries.getOrThrow(RegistryKeys.ENCHANTMENT);
        RegistryEntry<Enchantment> self = all.getOrThrow(key);
        List<String> clashes = all.streamEntries().filter(other -> !other.equals(self) && !Enchantment.canBeCombined(self, other))
                .map(other -> other.value().description().getString()).sorted().toList();
        return new Info(name, List.of(UtilityBookScreen.book(registries, key, level)), from, does, goesOn, clashes.isEmpty() ? "nothing." : String.join(", ", clashes) + ".");
    }

    private static ItemStack bossItem(RegistryWrapper.WrapperLookup registries, String tag) {
        return StructureBossDrops.shown(registries, tag).getLast().stack(); // a boss's unique item is listed last
    }

    private static ItemStack json(RegistryWrapper.WrapperLookup registries, String stack) {
        return UtilityBookScreen.stack(registries, JsonParser.parseString(stack));
    }

    // A chest potion: custom colour, name and effects.
    private static ItemStack potion(RegistryWrapper.WrapperLookup registries, int colour, String name, String nameColour, String effects) {
        String stack = "{\"id\":\"minecraft:potion\",\"components\":{\"minecraft:custom_name\":{\"text\":\"" + name + "\",\"italic\":false,\"color\":\"" + nameColour + "\"},"
                + "\"minecraft:potion_contents\":{\"custom_color\":" + colour + ",\"custom_effects\":[" + effects + "]}}}";
        return json(registries, stack);
    }
}
