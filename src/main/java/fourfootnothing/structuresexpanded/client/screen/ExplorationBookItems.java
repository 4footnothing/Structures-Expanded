package fourfootnothing.structuresexpanded.client.screen;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Chapter;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Fact;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Page;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Topic;
import fourfootnothing.structuresexpanded.client.screen.ExplorationBookInfo.Info;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryWrapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static fourfootnothing.structuresexpanded.client.screen.BookParts.fact;

// The Book of Exploration's Items: Ores (where each is found, what drops it, its smelting and crafting), Weapons & Gear, Enchantments
// (what each does, its levels, where it comes from, how it's crafted), Potions (with their brews), Blocks, Locator Books and Special Items.
// Each item's page, then its recipe pages from ExplorationBookCrafting. Every list in alphabetical order.
final class ExplorationBookItems {

    private static final Map<String, String> USED_IN = Map.of("Fertilizer", "Crafting the Replant book.");
    private static final Map<String, String> LOCATED = Map.ofEntries(Map.entry("copper_temple", "Copper Temples"), Map.entry("witches_tree", "Witches Trees"), Map.entry("husks_hold", "Husks Holds"), Map.entry("villager_compound", "Villager Compounds"),
            Map.entry("mushroom_house", "Mushroom Houses"), Map.entry("nether_cage", "Nether Cages (in the Nether)"), Map.entry("skeleton_skull", "Skeleton Skulls (in the Nether)"), Map.entry("illager_camp", "Illager Camps"),
            Map.entry("ice_spire", "Ice Spires"), Map.entry("graveyard", "Graveyards"), Map.entry("spider_tunnels", "Spiders Nest"));
    private static final Map<String, String> LOCATOR_DROPS = Map.of("illager_camp", " Illagossa drops one.", "ice_spire", " The Illusioner's Pupil drops one.");

    private ExplorationBookItems() {
    }

    static Chapter chapter(RegistryWrapper.WrapperLookup registries) {
        return Chapter.of("Items", new ItemStack(Items.DIAMOND_SWORD), null, List.of(
                Chapter.topics("Ores", new ItemStack(ModBlocks.ICEOLITE_ORE), "Choose an ore to see where it is found, what drops it, and how it is "
                        + "smelted and crafted.", abc(ores(registries))),
                Chapter.topics("Weapons and Gear", new ItemStack(Items.BOW), null, abc(topics(ExplorationBookInfo.weapons(registries), ExplorationBookCrafting.weapons(registries)))),
                Chapter.topics("Enchantments", new ItemStack(Items.ENCHANTED_BOOK), null, abc(topics(ExplorationBookInfo.enchantedBooks(registries), ExplorationBookCrafting.enchantments(registries)))),
                Chapter.topics("Potions", new ItemStack(Items.POTION), null, abc(topics(ExplorationBookInfo.potions(registries), ExplorationBookCrafting.brews(registries)))),
                Chapter.topics("Blocks", new ItemStack(ModBlocks.CERAMI_BRICKS), null, abc(blocks(registries))),
                Chapter.topics("Locator Books", new ItemStack(Items.BOOK), null, abc(locators(registries))),
                Chapter.topics("Special Items", new ItemStack(Items.CARROT), null, abc(specialItems(registries)))));
    }

    private static List<Topic> abc(List<Topic> topics) {
        return topics.stream().sorted(Comparator.comparing(Topic::name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private static List<Topic> ores(RegistryWrapper.WrapperLookup registries) {
        Map<String, List<Page>> recipes = ExplorationBookCrafting.ores(registries);
        return List.of(
                ore("Iceolite", recipes, List.of(ModBlocks.ICEOLITE_ORE, ModBlocks.HARDENED_ICEOLITE, ModBlocks.ICEOLITE, ModBlocks.ICEOLITE_BLOCK),
                        fact("Biomes", "Snowy biomes."), fact("Y Level", "0 to 30, veins of about 3-7."),
                        fact("Mined", "Drops hardened iceolite (Silk Touch: the ore). Smelt either into iceolite."),
                        fact("Dropped By", "The Illusioner's Pupil: 8-12. The Illusioner: 12-48. Lancaster sells 4 for an emerald."),
                        fact("Used For", "Ice Spire Locator, Freezing Arrows, Iceolite Block, Ice Walker, copying the Iceolite Upgrade, deep blue armour trims.")),
                ore("Cerami", recipes, List.of(ModBlocks.CERAMI_ORE, ModBlocks.CERAMI),
                        fact("Biomes", "Deserts, in the sandstone under the sand; many more in the Desert Caves."), fact("Y Level", "In the desert's sandstone, clumps of 3-6."),
                        fact("Mined", "1-3 cerami with any pickaxe (Fortune adds more)."),
                        fact("Dropped By", "Husks in desert biomes and red husks: 0-2 (+0-1 a Looting level). Desert and Mesa Ruins chests: 0-3."),
                        fact("Used For", "Cerami Bricks, the Cerami Upgrade, terracotta orange armour trims.")),
                ore("Iridium", recipes, List.of(ModBlocks.IRIDIUM_ORE, ModBlocks.DEEPSLATE_IRIDIUM_ORE, ModBlocks.IRIDIUM),
                        fact("Biomes", "Jungles (Lush Jungle too), Montane Jungle and mangrove swamps."),
                        fact("Y Level", "-30 to 30 (in Montane Jungle mountains up to 260), clumps of 1-3. The deepslate kind in deepslate."),
                        fact("Mined", "1 iridium with an iron pickaxe or better (Fortune adds more)."), fact("Dropped By", "No mobs."),
                        fact("Used For", "The Iridium Upgrade I and II, jade green armour trims.")));
    }

    private static Topic ore(String name, Map<String, List<Page>> recipes, List<ItemConvertible> forms, Fact... facts) {
        return BookParts.item(name, forms.stream().map(ItemStack::new).toList(), List.of(facts), null, recipes.getOrDefault(name, List.of()));
    }

    // An item's page (what it does first, then its levels / what it goes on / where it comes from), then its recipe pages.
    private static List<Topic> topics(List<Info> items, Map<String, List<Page>> recipes) {
        return items.stream().map(item -> {
            List<Fact> facts = new ArrayList<>(List.of(BookParts.text(item.does())));
            if (item.levels() != null) {
                facts.add(fact("Levels", item.levels()));
            }
            if (item.goesOn() != null) {
                facts.add(fact("Goes On", item.goesOn()));
                facts.add(fact("Not With", item.notWith()));
            }
            facts.add(fact("From", item.from()));
            if (USED_IN.containsKey(item.name())) {
                facts.add(fact("Used In", USED_IN.get(item.name())));
            }
            return BookParts.item(item.name(), item.icons(), facts, null, recipes.getOrDefault(item.name(), List.of()));
        }).toList();
    }

    private static List<Topic> blocks(RegistryWrapper.WrapperLookup registries) {
        List<Topic> blocks = new ArrayList<>(ExplorationBookCrafting.blocks(registries));
        blocks.add(BookParts.item("Mosscerna Log", List.of(new ItemStack(ModBlocks.MOSSCERNA_LOG), new ItemStack(ModBlocks.STRIPPED_MOSSCERNA_LOG)),
                List.of(fact("From", "No tree grows it yet: the creative menu only. Strip it with an axe.")), "Makes mosscerna wood and planks, which make the rest of the set.", List.of()));
        return blocks;
    }

    private static List<Topic> locators(RegistryWrapper.WrapperLookup registries) {
        List<Page> recipes = ExplorationBookCrafting.locators(registries);
        List<String> kinds = ExplorationBookCrafting.LOCATORS;
        List<Topic> topics = new ArrayList<>();
        for (int i = 0; i < kinds.size(); i++) {
            String kind = kinds.get(i);
            ItemStack book = BookData.recipeResult(registries, kind + "_locator");
            topics.add(BookParts.item(BookData.name(book).getString(), List.of(book), List.of(fact("Finds", LOCATED.get(kind) + "."),
                            fact("From", "Crafted (once unlocked). Lancaster sells two." + LOCATOR_DROPS.getOrDefault(kind, ""))),
                    "Use it to list the nearest ones, with their coordinates and distance.", List.of(recipes.get(i))));
        }
        return topics;
    }

    private static List<Topic> specialItems(RegistryWrapper.WrapperLookup registries) {
        return topics(ExplorationBookInfo.specialItems(registries), Stream.concat(ExplorationBookCrafting.items(registries).entrySet().stream(),
                Stream.of(Map.entry("Book of Exploration", List.of(ExplorationBookCrafting.recipe(registries, "book_of_exploration")))))
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
    }
}
