package fourfootnothing.structuresexpanded.client.screen;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Chapter;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Gap;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Page;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Part;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Row;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Step;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Topic;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Unlock;
import fourfootnothing.structuresexpanded.enchant.Fertiliser;
import fourfootnothing.structuresexpanded.enchant.Fireball;
import fourfootnothing.structuresexpanded.enchant.Hasty;
import fourfootnothing.structuresexpanded.enchant.HeavyBlow;
import fourfootnothing.structuresexpanded.enchant.Leap;
import fourfootnothing.structuresexpanded.enchant.LevelFiveBooks;
import fourfootnothing.structuresexpanded.enchant.LoggerEnchant;
import fourfootnothing.structuresexpanded.enchant.QuickChargeBooks;
import fourfootnothing.structuresexpanded.enchant.Replant;
import fourfootnothing.structuresexpanded.enchant.StripMiner;
import fourfootnothing.structuresexpanded.item.SmithingUpgrade;
import fourfootnothing.structuresexpanded.potion.ModPotions;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

// The Book of Exploration's Crafting: every recipe, brew and anvil combination, by kind. A crafting page is read from the recipe file and
// says what unlocks it (UNLOCKS: the visible advancement that gives the recipe; the rest unlock on picking up an ingredient). The Items
// and Flora chapters show the same pages after each item's own.
final class ExplorationBookCrafting {

    private static final String OUT_AND_ABOUT = "outpost/enter_outpost";
    private static final Map<String, String> UNLOCKS = Map.ofEntries(
            Map.entry("copper_temple_locator", "monument/enter_copper_temple"), Map.entry("witches_tree_locator", OUT_AND_ABOUT),
            Map.entry("husks_hold_locator", OUT_AND_ABOUT), Map.entry("villager_compound_locator", OUT_AND_ABOUT), Map.entry("mushroom_house_locator", OUT_AND_ABOUT),
            Map.entry("nether_cage_locator", OUT_AND_ABOUT), Map.entry("skeleton_skull_locator", OUT_AND_ABOUT), Map.entry("illager_camp_locator", "scout/defensive_win"),
            Map.entry("ice_spire_locator", "monument/enter_ice_spire"), Map.entry("graveyard_locator", OUT_AND_ABOUT), Map.entry("spider_tunnels_locator", OUT_AND_ABOUT), Map.entry("logger_book", "collection/logger"), Map.entry("hasty_book", "mining/miner"),
            Map.entry("heavy_blow_book", "combat/servant"), Map.entry("rocketry_book", "explorer/mile_high_club"), Map.entry("fertiliser_book", "outpost/natures_gift_witches_tree"),
            Map.entry("totem_of_undying", "other/unlock_totem_recipe"), Map.entry("enchanted_golden_apple", "other/e_gap"), Map.entry("boosted_carrot", "explorer/giddy_up"),
            Map.entry("enderman_pearl", "explorer/teleporter"), Map.entry("insomniac", "other/late_nights"),
            Map.entry("long_road_carrot", "explorer/taking_the_long_road"), Map.entry("portal_pearl", "explorer/portal_gun"));

    private ExplorationBookCrafting() {
    }

    static Page recipe(RegistryWrapper.WrapperLookup registries, String id) {
        return BookData.recipe(registries, id, UNLOCKS.get(id));
    }

    static Page recipe(RegistryWrapper.WrapperLookup registries, String id, String note) {
        return BookData.recipe(registries, id, UNLOCKS.get(id), note);
    }

    static Chapter chapter(RegistryWrapper.WrapperLookup registries) {
        return Chapter.of("Crafting", new ItemStack(Items.CRAFTING_TABLE), null, List.of(
                topics("Potions", Items.BREWING_STAND, brews(registries)),
                topics("Weapons", Items.ARROW, weapons(registries)),
                topics("Items", Items.CARROT, items(registries)),
                topics("Enchantment Books", Items.ENCHANTED_BOOK, enchantments(registries)),
                Chapter.topics("Locator Books", new ItemStack(Items.BOOK), null, locators(registries).stream().map(page -> BookParts.recipes(List.of(page))).toList()),
                Chapter.topics("Ores and Smelting", new ItemStack(Items.FURNACE), null, ores(registries).entrySet().stream()
                        .map(ore -> new Topic(ore.getKey(), BookParts.icon(ore.getValue().getFirst()), ore.getValue())).toList()),
                Chapter.topics("Blocks", new ItemStack(ModBlocks.CERAMI_BRICKS), null, blocks(registries)),
                Chapter.topics("Flora", new ItemStack(Items.PINK_DYE), null, ExplorationBookFlora.recipeTopics(registries)),
                topics("Vanilla Items", Items.TOTEM_OF_UNDYING, vanilla(registries)),
                topics("Books", Items.WRITABLE_BOOK, Map.of("Book of Exploration", List.of(recipe(registries, "book_of_exploration"))))));
    }

    // One topic per entry: its name and pages.
    private static Chapter topics(String name, Item icon, Map<String, List<Page>> pages) {
        return Chapter.topics(name, new ItemStack(icon), null, pages.entrySet().stream()
                .map(entry -> new Topic(entry.getKey(), BookParts.icon(entry.getValue().getFirst()), entry.getValue())).toList());
    }

    // ---- potions: each one's brewing steps, keyed by the name ExplorationBookInfo gives it

    static Map<String, List<Page>> brews(RegistryWrapper.WrapperLookup registries) {
        Map<String, List<Page>> brews = new LinkedHashMap<>();
        brews.put("Copper Cure", brew(ModPotions.COPPER_CURE, null, null, step(Potions.AWKWARD, Items.RAW_COPPER, ModPotions.COPPER_CURE),
                step(ModPotions.COPPER_CURE, Items.COPPER_INGOT, ModPotions.LONG_COPPER_CURE), step(ModPotions.LONG_COPPER_CURE, Items.COPPER_BLOCK, ModPotions.LONGER_COPPER_CURE)));
        brews.put("Heated Up", brew(ModPotions.HEATED_UP, null, null, step(Potions.AWKWARD, Items.MAGMA_CREAM, Potions.FIRE_RESISTANCE),
                step(Potions.FIRE_RESISTANCE, Items.MAGMA_CREAM, ModPotions.HEATED_UP), step(ModPotions.HEATED_UP, Items.BLAZE_POWDER, ModPotions.LONG_HEATED_UP),
                step(ModPotions.LONG_HEATED_UP, Items.BLAZE_ROD, ModPotions.LONGER_HEATED_UP)));
        brews.put("Golden Touch", brew(ModPotions.GOLDEN_TOUCH, "Splash potions and tipped arrows last a tenth as long.", null, step(Potions.AWKWARD, Items.GHAST_TEAR, Potions.REGENERATION),
                step(Potions.REGENERATION, Items.GOLD_NUGGET, ModPotions.GOLDEN_TOUCH), step(ModPotions.GOLDEN_TOUCH, Items.GOLD_INGOT, ModPotions.LONG_GOLDEN_TOUCH),
                step(ModPotions.LONG_GOLDEN_TOUCH, Items.GOLD_BLOCK, ModPotions.LONGER_GOLDEN_TOUCH)));
        brews.put("Ice Walker", brew(ModPotions.ICE_WALKER, null, null,
                step(Potions.WATER, Items.REDSTONE, Potions.MUNDANE), step(Potions.MUNDANE, ModBlocks.ICEOLITE, ModPotions.ICE_WALKER),
                step(ModPotions.ICE_WALKER, ModBlocks.HARDENED_ICEOLITE, ModPotions.LONG_ICE_WALKER)));
        brews.put("Everlasting Swiftness", brew(ModPotions.EVERLASTING_SPEED, "Long Swiftness and strong Swiftness together.", "explorer/ultra_marathon",
                step(Potions.AWKWARD, Items.SUGAR, Potions.SWIFTNESS), step(Potions.SWIFTNESS, Items.REDSTONE, Potions.LONG_SWIFTNESS),
                new Step(BookData.potion(Potions.LONG_SWIFTNESS), BookData.potion(Potions.STRONG_SWIFTNESS), BookData.potion(ModPotions.EVERLASTING_SPEED))));
        brews.put("Rower", brew(ModPotions.ROWER, null, "explorer/row_row_row_your_boat",
                step(Potions.AWKWARD, Items.SUGAR, Potions.SWIFTNESS), step(Potions.SWIFTNESS, Items.GLOWSTONE_DUST, Potions.STRONG_SWIFTNESS),
                step(Potions.STRONG_SWIFTNESS, Items.WATER_BUCKET, ModPotions.ROWER)));
        brews.put("Everlasting Swiftness II", brew(ModPotions.EVERLASTING_SPEED_2, null, "explorer/i_could_walk_500_miles",
                step(ModPotions.EVERLASTING_SPEED, Items.SUGAR, ModPotions.EVERLASTING_SPEED_2)));
        brews.put("Rower II", brew(ModPotions.ROWER_2, null, "explorer/rowing_across_the_channel", step(ModPotions.ROWER, Items.DIAMOND_SHOVEL, ModPotions.ROWER_2)));
        return brews;
    }

    private static List<Page> brew(RegistryEntry<Potion> potion, @Nullable String note, @Nullable String advancement, Step... steps) {
        List<Part> parts = new ArrayList<>(List.of(steps));
        parts.add(new Gap(4));
        if (note != null) {
            parts.add(BookParts.text(note));
        }
        parts.add(new Unlock(advancement == null ? List.of() : List.of(advancement)));
        return List.of(new Page(Text.literal(BookData.potion(potion).getName().getString()), parts));
    }

    private static Step step(RegistryEntry<Potion> from, Item ingredient, RegistryEntry<Potion> to) {
        return new Step(BookData.potion(from), new ItemStack(ingredient), BookData.potion(to));
    }

    // ---- enchanted books: each one's recipe and anvil levels, keyed by the name ExplorationBookInfo gives it

    static Map<String, List<Page>> enchantments(RegistryWrapper.WrapperLookup registries) {
        Map<String, List<Page>> books = new LinkedHashMap<>();
        books.put("Logger", then(recipe(registries, "logger_book"), levels(registries, "Logger II - IV", LoggerEnchant.KEY, 4,
                List.of("collection/logging_co", "collection/deforestation", "collection/no_more_trees"))));
        books.put("Hasty", then(recipe(registries, "hasty_book"), levels(registries, "Hasty II - IV", Hasty.KEY, 4,
                List.of("mining/drilling_machine", "mining/excavator", "mining/tunnel_borer"))));
        books.put("Heavy Blow", then(recipe(registries, "heavy_blow_book"), levels(registries, "Heavy Blow II - IV", HeavyBlow.KEY, 4,
                List.of("combat/squire", "combat/knight", "combat/unnoble_knight"))));
        books.put("Strip Miner", levels(registries, "Strip Miner II", StripMiner.KEY, 2, null));
        books.put("Rocketry", List.of(recipe(registries, "rocketry_book")));
        books.put("Fertilizer", then(recipe(registries, "fertiliser_book"), levels(registries, "Fertilizer II - IV", Fertiliser.KEY, 4, null)));
        books.put("Replant", then(recipe(registries, "replant_book"), levels(registries, "Replant II - III", Replant.KEY, 3, null)));
        books.put("Leap", then(recipe(registries, "leap_book"), levels(registries, "Leap II - III", Leap.KEY, 3, null)));
        books.put("Random Tip", List.of(recipe(registries, "random_tip_book")));
        books.put("Fireball", levels(registries, "Fireball II - III", Fireball.KEY, 3, null));
        books.put("No Gravity", List.of(recipe(registries, "no_gravity_book")));
        books.put("Projectile Protection V", List.of(anvil(registries, "Projectile Protection V", Enchantments.PROJECTILE_PROTECTION, 4, LevelFiveBooks.LEVEL,
                "Combine two Projectile Protection IV books on an anvil. A level 30 enchanting table sometimes gives V too.", null)));
        books.put("Feather Falling V", List.of(anvil(registries, "Feather Falling V", Enchantments.FEATHER_FALLING, 4, LevelFiveBooks.LEVEL,
                "Combine two Feather Falling IV books on an anvil. A level 30 enchanting table sometimes gives V too.", null)));
        books.put("Depth Strider IV", List.of(anvil(registries, "Depth Strider IV", Enchantments.DEPTH_STRIDER, 3, 4,
                "Combine two Depth Strider III books on an anvil.", "explorer/olympic_swimmer")));
        books.put("Quick Charge V", List.of(anvil(registries, "Quick Charge V", Enchantments.QUICK_CHARGE, QuickChargeBooks.DROPPED, QuickChargeBooks.MAX,
                "Combine two Quick Charge IV books on an anvil.", null)));
        return books;
    }

    private static List<Page> then(Page first, List<Page> rest) {
        return Stream.concat(Stream.of(first), rest.stream()).toList();
    }

    private static Page anvil(RegistryWrapper.WrapperLookup registries, String title, RegistryKey<Enchantment> enchantment, int from, int to, String note, @Nullable String advancement) {
        ItemStack book = BookData.book(registries, enchantment, from);
        return new Page(Text.literal(title), List.of(new Step(book, book.copy(), BookData.book(registries, enchantment, to)), new Gap(4), BookParts.text(note),
                new Unlock(advancement == null ? List.of() : List.of(advancement))));
    }

    // A book's higher levels: two equal books make the next level on an anvil (each once its advancement is done, if 'advancements'
    // is given: one per level from II up), over as many pages as the advancement lines need.
    private static List<Page> levels(RegistryWrapper.WrapperLookup registries, String title, RegistryKey<Enchantment> enchantment, int max, @Nullable List<String> advancements) {
        List<Part> steps = new ArrayList<>();
        for (int level = 1; level < max; level++) {
            steps.add(new Step(BookData.book(registries, enchantment, level), "+", BookData.book(registries, enchantment, level), BookData.book(registries, enchantment, level + 1),
                    advancements == null ? null : advancements.get(level - 1)));
        }
        List<Part> tail = new ArrayList<>(List.of(new Gap(4), BookParts.text(advancements == null ? "Two books of the same level make the next on an anvil."
                : "Two books of the same level make the next on an anvil, once you have the advancement under it.")));
        if (advancements == null) {
            tail.add(new Unlock(List.of()));
        }
        return BookParts.paged(title, List.of(), steps, tail);
    }

    // ---- the rest

    static final List<String> LOCATORS = List.of("copper_temple", "witches_tree", "husks_hold", "villager_compound", "mushroom_house", "nether_cage",
            "skeleton_skull", "illager_camp", "ice_spire", "graveyard", "spider_tunnels");

    static List<Page> locators(RegistryWrapper.WrapperLookup registries) {
        return LOCATORS.stream().map(name -> recipe(registries, name + "_locator")).toList();
    }

    static Map<String, List<Page>> weapons(RegistryWrapper.WrapperLookup registries) {
        return Map.of("Freezing Arrow", List.of(recipe(registries, "freezing_arrow")));
    }

    // Special items' recipes and the smithing templates' uses, keyed by the name ExplorationBookInfo gives them.
    static Map<String, List<Page>> items(RegistryWrapper.WrapperLookup registries) {
        Map<String, List<Page>> items = new LinkedHashMap<>();
        items.put("Boosted Carrot", List.of(recipe(registries, "boosted_carrot")));
        items.put("Enderman Pearl", List.of(recipe(registries, "enderman_pearl")));
        items.put("Long Road Carrot", List.of(recipe(registries, "long_road_carrot")));
        items.put("Portal Pearl", List.of(recipe(registries, "portal_pearl")));
        items.put("Insomniac", List.of(recipe(registries, "insomniac")));
        items.put("Bottle o' Safety", List.of(recipe(registries, "bottle_o_safety")));
        items.put("Iceolite Upgrade", List.of(recipe(registries, "iceolite_upgrade_smithing_template"), smithing("Iceolite Upgrade", SmithingUpgrade.ICEOLITE.item,
                List.of(new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.IRON_HELMET), new ItemStack(Items.NETHERITE_LEGGINGS), new ItemStack(Items.LEATHER_BOOTS),
                        new ItemStack(Items.ELYTRA)), "Any armour piece or elytra", ModBlocks.HARDENED_ICEOLITE,
                "In a smithing table: the piece gets +1 Armor Toughness, once. A diamond piece keeps it when upgraded to netherite.")));
        items.put("Cerami Upgrade", List.of(recipe(registries, "cerami_upgrade_smithing_template"), smithing("Cerami Upgrade", SmithingUpgrade.CERAMI.item,
                List.of(new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.NETHERITE_AXE), new ItemStack(Items.STONE_SHOVEL),
                        new ItemStack(Items.MACE)), "Any tool, sword or mace", ModBlocks.CERAMI,
                "In a smithing table: the item gets +0.2 Attack Speed, once. A diamond one keeps it when upgraded to netherite.")));
        items.put("Cerami Upgrade II", List.of(recipe(registries, "cerami_upgrade_2_smithing_template"), smithing("Cerami Upgrade II", SmithingUpgrade.CERAMI_2.item,
                List.of(new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.MACE)), "A Cerami Upgraded tool, sword or mace", ModBlocks.CERAMI,
                "In a smithing table: another +0.2 Attack Speed, once, only on an item with the Cerami Upgrade.")));
        List<ItemStack> weapons = List.of(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.DIAMOND_AXE), new ItemStack(Items.MACE), new ItemStack(Items.TRIDENT));
        items.put("Iridium Upgrade", List.of(recipe(registries, "iridium_upgrade_smithing_template"), smithing("Iridium Upgrade", SmithingUpgrade.IRIDIUM.item, weapons,
                "A sword, axe, mace or trident", ModBlocks.IRIDIUM,
                "In a smithing table: the item gets +1 Life Steal, once (your hits with it heal you 10% of their damage). A diamond one keeps it when upgraded to netherite.")));
        items.put("Iridium Upgrade II", List.of(recipe(registries, "iridium_upgrade_2_smithing_template"), smithing("Iridium Upgrade II", SmithingUpgrade.IRIDIUM_2.item, weapons,
                "An Iridium Upgraded weapon", ModBlocks.IRIDIUM, "In a smithing table: another +1 Life Steal, once, only on an item with the Iridium Upgrade.")));
        return items;
    }

    private static Page smithing(String name, Item template, List<ItemStack> bases, String base, Item addition, String note) {
        return new Page(Text.literal("Using the " + name), List.of(new Row(List.of(new ItemStack(template)), Text.literal(name)), new Row(bases, Text.literal(base)),
                new Row(List.of(new ItemStack(addition)), Text.literal(addition.getName().getString())), new Gap(4), BookParts.text(note)));
    }

    // Each ore's smelting (furnace, then blast furnace) and crafting, keyed by ore.
    static Map<String, List<Page>> ores(RegistryWrapper.WrapperLookup registries) {
        Map<String, List<Page>> ores = new LinkedHashMap<>();
        ores.put("Iceolite", Stream.of("iceolite_ore_smelting", "iceolite_smelting", "iceolite_ore_blasting", "iceolite_blasting", "iceolite_block", "iceolite_block_uncrafting")
                .map(id -> recipe(registries, id)).toList());
        ores.put("Cerami", Stream.of("cerami_ore_smelting", "cerami_ore_blasting", "cerami_bricks").map(id -> recipe(registries, id)).toList());
        ores.put("Iridium", Stream.of("iridium_from_smelting_iridium_ore", "iridium_from_smelting_deepslate_iridium_ore", "iridium_from_blasting_iridium_ore",
                "iridium_from_blasting_deepslate_iridium_ore").map(id -> recipe(registries, id)).toList());
        return ores;
    }

    // A topic per block: its crafting recipe, then its stonecutter one if it has one.
    static List<Topic> blocks(RegistryWrapper.WrapperLookup registries) {
        List<Topic> blocks = new ArrayList<>();
        blocks.add(BookParts.recipes(List.of(recipe(registries, "iceolite_block"), recipe(registries, "iceolite_block_uncrafting"))));
        blocks.add(BookParts.recipes(List.of(recipe(registries, "cerami_bricks"))));
        for (String cut : List.of("cerami_brick_stairs", "cerami_brick_slab", "cerami_brick_wall")) {
            blocks.add(BookParts.recipes(List.of(recipe(registries, cut), recipe(registries, cut + "_from_cerami_bricks_stonecutting"))));
        }
        blocks.add(BookParts.recipes(List.of(recipe(registries, "chiseled_cerami_bricks"), recipe(registries, "chiseled_cerami_bricks_from_cerami_bricks_stonecutting"))));
        for (String cut : List.of("cracked_stone_brick_stairs", "cracked_stone_brick_slab", "cracked_stone_brick_wall")) {
            blocks.add(BookParts.recipes(List.of(recipe(registries, cut), recipe(registries, cut + "_from_cracked_stone_bricks_stonecutting"))));
        }
        for (String cut : List.of("smooth_stone_stairs", "smooth_stone_wall")) {
            blocks.add(BookParts.recipes(List.of(recipe(registries, cut), recipe(registries, cut + "_from_smooth_stone_stonecutting"))));
        }
        for (String wood : List.of("mosscerna_wood", "stripped_mosscerna_wood", "mosscerna_planks", "mosscerna_stairs", "mosscerna_slab", "mosscerna_fence",
                "mosscerna_fence_gate", "mosscerna_door", "mosscerna_trapdoor", "mosscerna_button")) {
            blocks.add(BookParts.recipes(List.of(recipe(registries, wood))));
        }
        return blocks;
    }

    private static Map<String, List<Page>> vanilla(RegistryWrapper.WrapperLookup registries) {
        Map<String, List<Page>> vanilla = new LinkedHashMap<>();
        vanilla.put("Totem of Undying", List.of(recipe(registries, "totem_of_undying")));
        vanilla.put("Enchanted Golden Apple", List.of(recipe(registries, "enchanted_golden_apple")));
        vanilla.put("Suspicious Stew", List.of(recipe(registries, "suspicious_stew_from_mycena", "Any two mycena but orange. Glowing for 2 minutes and Poison for 10 seconds."),
                recipe(registries, "suspicious_stew_from_orange_mycena", "Any mycena and an orange mycena. Fire Resistance for 30 seconds and Glowing for 1 minute.")));
        return vanilla;
    }
}
