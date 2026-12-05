package fourfootnothing.structuresexpanded.client.screen;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Chapter;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Page;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Topic;
import net.minecraft.block.Block;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static fourfootnothing.structuresexpanded.client.screen.BookParts.fact;

// The Book of Exploration's Flora, by kind: each plant, where it grows, what it crafts into, then those recipes. "Swamps" = swamp and
// mangrove swamp, "jungles" = jungle, sparse jungle, bamboo jungle Montane Jungle and Lush Jungle.
final class ExplorationBookFlora {

    private static final String SPARSE_NOTE = "Place one on a sparse block of the same kind to turn it back into full leaves.";
    private static final String MYCENA = "Caves under every overworld biome but the deep dark and lush caves. It glows. Bone meal sets a new one on free floor within 2 blocks.";
    private static final String LILY_PADS = "Rivers, round lily pads. Bone meal on a lily pad grows one.";
    private static final String LEPTOSPERMUM = "Taigas, snowy biomes, windswept forests and cold plains.";

    private record Plant(String name, ItemConvertible item, String found, String... recipes) {
    }

    private record Kind(String name, ItemConvertible icon, List<Plant> plants) {
    }

    private static final List<Kind> KINDS = List.of(
            new Kind("Grasses", ModBlocks.THICK_GRASS, List.of(
                    new Plant("Yellow Grass", ModBlocks.YELLOW_GRASS, "Swamps.", "yellow_dye_from_yellow_grass"),
                    new Plant("Pink Grass", ModBlocks.PINK_GRASS, "Plains and sunflower plains.", "pink_dye_from_pink_grass"),
                    new Plant("Thick Grass", ModBlocks.THICK_GRASS, "Big patches in plains. Bone meal on tall grass."),
                    new Plant("Thick Dry Grass", ModBlocks.THICK_DRY_GRASS, "Big patches in deserts. Bone meal on tall dry grass."),
                    new Plant("Sword Grass", ModBlocks.SWORD_GRASS, "River banks."),
                    new Plant("Yellow Bulb Grass", ModBlocks.YELLOW_BULB_GRASS, "Birch forests.", "yellow_dye_from_yellow_bulb_grass"),
                    new Plant("Lomandra", ModBlocks.LOMANDRA, "Birch forests.", "yellow_dye_from_lomandra"),
                    new Plant("Ficinia", ModBlocks.FICINIA, "Swamps.", "brown_dye_from_ficinia"),
                    new Plant("Blue Weeds", ModBlocks.BLUE_WEEDS, "Snowy plains, snowy taiga and groves.", "blue_dye_from_blue_weeds"),
                    new Plant("Orange Weeds", ModBlocks.ORANGE_WEEDS, "Birch forests.", "orange_dye_from_orange_weeds"))),
            new Kind("Flowers and Shrubs", ModBlocks.WARATAH, List.of(
                    new Plant("Waratah", ModBlocks.WARATAH, "Mangrove swamps, on the mud. It can be potted.", "red_dye_from_waratah"),
                    new Plant("Lycoris", ModBlocks.LYCORIS, "Plains, forests and dense forests, in bunches of 2-6. It can be potted.", "red_dye_from_lycoris"),
                    new Plant("Green Leptospermum", ModBlocks.GREEN_LEPTOSPERMUM, LEPTOSPERMUM),
                    new Plant("White Leptospermum", ModBlocks.WHITE_LEPTOSPERMUM, LEPTOSPERMUM, "white_dye_from_white_leptospermum"),
                    new Plant("Pink Leptospermum", ModBlocks.PINK_LEPTOSPERMUM, LEPTOSPERMUM, "pink_dye_from_pink_leptospermum"),
                    new Plant("Dicksonia", ModBlocks.DICKSONIA, "Forests, Dense Forests and dark forests."),
                    new Plant("Ball Bush", ModBlocks.BALL_BUSH, "Savannas, in groups of 2-7."))),
            new Kind("Water Plants", ModBlocks.WATER_LILY, List.of(
                    new Plant("Cattail", ModBlocks.CATTAIL, "Swamps."),
                    new Plant("Sparganium", ModBlocks.SPARGANIUM, "Swamps."),
                    new Plant("Water Hyacinths", ModBlocks.EICHHORNIA, LILY_PADS, "purple_dye_from_eichhornia"),
                    new Plant("White Water Lily", ModBlocks.WATER_LILY, LILY_PADS, "white_dye_from_water_lily"),
                    new Plant("Red Water Lily", ModBlocks.RED_WATER_LILY, LILY_PADS, "red_dye_from_red_water_lily"),
                    new Plant("Lily Pad Bunch", ModBlocks.LILY_PAD_BUNCH, "Rivers, round lily pads."))),
            new Kind("Mushrooms", ModBlocks.BLUE_MYCENA, List.of(
                    new Plant("Blue Mycena", ModBlocks.BLUE_MYCENA, "Caves under every overworld biome but lush caves; the only mycena in the deep dark. It glows. Bone meal sets a new one on free floor within 2 blocks.", "blue_dye_from_blue_mycena", "suspicious_stew_from_mycena", "suspicious_stew_from_orange_mycena"),
                    new Plant("Brown Mycena", ModBlocks.BROWN_MYCENA, MYCENA, "brown_dye_from_brown_mycena", "suspicious_stew_from_mycena", "suspicious_stew_from_orange_mycena"),
                    new Plant("Orange Mycena", ModBlocks.ORANGE_MYCENA, "Caves below y 0, only beside lava. It glows. Bone meal sets a new one on free floor within 2 blocks.",
                            "orange_dye_from_orange_mycena", "suspicious_stew_from_orange_mycena"),
                    new Plant("Pink Mycena", ModBlocks.PINK_MYCENA, MYCENA, "pink_dye_from_pink_mycena", "suspicious_stew_from_mycena", "suspicious_stew_from_orange_mycena"),
                    new Plant("Brown Anthracophyllum", ModBlocks.BROWN_ANTHRACOPHYLLUM, "Caves, and on fallen logs."),
                    new Plant("Yellow Anthracophyllum", ModBlocks.YELLOW_ANTHRACOPHYLLUM, "Caves, and on fallen logs."))),
            new Kind("Vines and Moss", ModBlocks.SPANISH_MOSS, List.of(
                    new Plant("Spanish Moss", ModBlocks.SPANISH_MOSS, "Hanging from cave ceilings under every overworld biome.", "gray_dye_from_spanish_moss"),
                    new Plant("Moss Vines", ModBlocks.MOSS_VINES, "Lush caves."),
                    new Plant("Bougainvillea", ModBlocks.BOUGAINVILLEA, "Mangrove swamps, lush caves and all over the Lush Jungle. A climbing vine.",
                            "pink_dye_from_bougainvillea"))));

    private ExplorationBookFlora() {
    }

    static Chapter chapter(RegistryWrapper.WrapperLookup registries) {
        List<Chapter> kinds = new java.util.ArrayList<>(KINDS.stream().map(kind -> Chapter.topics(kind.name(), new ItemStack(kind.icon()), null,
                kind.plants().stream().map(plant -> topic(registries, plant)).toList())).toList());
        kinds.add(Chapter.topics("Sparse Leaves", new ItemStack(ModBlocks.SPARSE_LEAVES.get(net.minecraft.block.Blocks.OAK_LEAVES)), null, sparseLeaves(registries).toList()));
        return Chapter.of("Flora", new ItemStack(ModBlocks.PINK_LEPTOSPERMUM), "Every plant Structures Expanded adds: where it grows and what it can be crafted into.", kinds);
    }

    private static Topic topic(RegistryWrapper.WrapperLookup registries, Plant plant) {
        List<Page> recipes = recipes(registries, plant);
        String makes = recipes.isEmpty() ? "Nothing: it's for decoration." : recipes.stream().map(page -> {
            ItemStack made = BookParts.icon(page);
            return made.getCount() + " " + BookData.name(made).getString();
        }).distinct().collect(Collectors.joining(", ")) + ".";
        return BookParts.item(plant.name(), List.of(new ItemStack(plant.item())), List.of(fact("Found", plant.found()), fact("Crafts Into", makes)), null, recipes);
    }

    private static List<Page> recipes(RegistryWrapper.WrapperLookup registries, Plant plant) {
        return Stream.of(plant.recipes()).map(id -> id.startsWith("suspicious_stew") ? ExplorationBookCrafting.recipe(registries, id, "Glowing for 2 minutes and Poison for 10 seconds.")
                : ExplorationBookCrafting.recipe(registries, id)).toList();
    }

    // Every tree's sparse leaves, in id order: crafted from its leaves.
    private static Stream<Topic> sparseLeaves(RegistryWrapper.WrapperLookup registries) {
        return ModBlocks.SPARSE_LEAVES.values().stream().sorted(Comparator.comparing(block -> Registries.BLOCK.getId(block).getPath())).map(block -> sparse(registries, block));
    }

    private static Topic sparse(RegistryWrapper.WrapperLookup registries, Block block) {
        Page recipe = ExplorationBookCrafting.recipe(registries, Registries.BLOCK.getId(block).getPath(), SPARSE_NOTE);
        String name = Text.translatable(block.getTranslationKey()).getString();
        return BookParts.item(name, List.of(new ItemStack(block)), List.of(fact("Found", "Crafted from its leaves: leaves with gaps between them.")), null, List.of(recipe));
    }

    // Crafting's Flora: each plant that crafts into something, with only its recipes.
    static List<Topic> recipeTopics(RegistryWrapper.WrapperLookup registries) {
        return Stream.concat(KINDS.stream().flatMap(kind -> kind.plants().stream()).filter(plant -> plant.recipes().length > 0)
                        .map(plant -> new Topic(plant.name(), new ItemStack(plant.item()), recipes(registries, plant))),
                sparseLeaves(registries).map(topic -> new Topic(topic.name(), topic.icon(), topic.pages().subList(topic.pages().size() - 1, topic.pages().size())))).toList();
    }
}
