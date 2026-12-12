package fourfootnothing.structuresexpanded.client.screen;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Chapter;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Fact;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Topic;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static fourfootnothing.structuresexpanded.client.screen.BookParts.fact;

// The Book of Exploration's Biomes: Ground and Underground, each biome of ours with what it is, the structures that generate in it (read
// from every structure's file, so it can't fall behind), its mobs and anything else found there.
final class ExplorationBookBiomes {

    // ids: the biome and any copies of it.
    private record Biome(String name, Item icon, List<String> ids, String about, String mobs, @Nullable String found) {
    }

    private static final List<Biome> GROUND = List.of(
            biome("Dense Forest", Items.OAK_LEAVES, "dense_forest", "A forest with its trees packed close.", "A forest's. Apple Followers in the Apple House.", "Dicksonia."),
            biome("Dense Taiga", Items.SPRUCE_LEAVES, "dense_taiga", "A taiga with its trees packed close.", "A taiga's.", "Leptospermum."),
            biome("Alpine Taiga", Items.SNOW_BLOCK, "alpine_taiga", "Taiga mountains, their tops under snow.", "A taiga's.", "Leptospermum."),
            biome("Montane Jungle", Items.JUNGLE_LEAVES, "montane_jungle", "Jungle mountains rising out of jungle foothills.",
                    "A jungle's. Glow Berry Followers in the Glow Berry House.", "Iridium ore, up to y 260 in the mountains. Emerald ore over y 150."),
            biome("Stony Flats", Items.STONE, "stony_flats", "Flat rocky land with hot springs, lying low like plains near sea level, where windswept hills would be. The land round it slopes smoothly down into it.", "A windswept hills'.",
                    "Only grass and bushes grow on it, no flowers. Its ores are mostly coal, iron and copper, and it has no emeralds."),
            biome("Lava Pools", Items.MAGMA_BLOCK, "lava_pools", "Stony flats with pools of lava.", "A windswept hills'.", "The stony flats' ores."),
            biome("Coloured Badlands", Items.ORANGE_TERRACOTTA, "coloured_badlands", "Badlands mounds banded in colour.", "The badlands'.", null),
            biome("Savanna Grassland", Items.SHORT_GRASS, "savanna_grassland", "Open savanna grass with few trees.", "A savanna's.", null),
            biome("Cold Plains", Items.ALLIUM, "cold_plains", "Plains in the cold, with a taiga's grass colour: no trees, only oak bushes (an oak log in leaves).",
                    "A plains'.", "Alliums, pink and white tulips, green, white and pink leptospermum, and now and then pumpkins."),
            biome("Calcite Cliffs", Items.CALCITE, "calcite_cliffs", "Long white cliffs along warm coasts, falling sharply into the sea and sloping gently down inland: grass on top, calcite all the way down. Rare.",
                    "A birch forest's.", "Birches, wildflowers and grass."),
            biome("Oasis", Items.SAND, "oasis", "Sand and water in the middle of a desert.", "A desert's.", null),
            biome("Creek", Items.WATER_BUCKET, "creek", "Creeks that run downhill from low land into a river, lake or the sea.", "Those of the land round it.",
                    "Half have mud banks, sugar cane and lily pads; the others are plain, like a small river. They take the look of the land round them: sand in deserts and on beaches, stone and gravel on stony shores and the stony flats."),
            biome("Lush Jungle", Items.MOSS_BLOCK, "lush_jungle", "Small patches inside jungles, thick with azalea trees, moss and azalea bushes.",
                    "The jungle's, and bees.", "Azalea trees (now and then with a beehive), moss and moss carpets, azalea bushes and saplings, bougainvillea, and the jungle's plants and ores."));

    private static final String EVERY_BIOME = "#minecraft:is_overworld"; // balloons: every Ground biome of ours is in it

    private static final List<Biome> UNDERGROUND = List.of(
            biome("Webbed Caves", Items.COBWEB, "webbed_caves", "Caves full of cobwebs.", "Only spiders (75%), cave spiders (20%) and spider jockeys (5%).", null),
            biome("Desert Caves", Items.SANDSTONE, "desert_caves", "Caves under deserts.", "Husks: here they spawn without seeing the sky.",
                    "Mostly coal, iron and cerami ore; no gold or copper."),
            biome("Red Desert Caves", Items.RED_SANDSTONE, "red_desert_caves", "Caves under the badlands.", "Red Husks.", "Mostly gold ore; no coal or copper. Red husks drop cerami and redstone."));

    private ExplorationBookBiomes() {
    }

    private static Biome biome(String name, Item icon, String id, String about, String mobs, @Nullable String found) {
        return new Biome(name, icon, ids(id), about, mobs, found);
    }

    private static List<String> ids(String... paths) {
        return java.util.Arrays.stream(paths).map(path -> Structuresexpanded.id(path).toString()).toList();
    }

    static Chapter chapter() {
        Map<StructureBookEntries.Entry, List<String>> structures = StructureBookEntries.ALL.stream() // each structure file read once
                .collect(Collectors.toMap(entry -> entry, entry -> ExplorationBookStructures.biomeIds(entry.id()), (a, b) -> a, LinkedHashMap::new));
        return Chapter.of("Biomes", new ItemStack(Items.GRASS_BLOCK), "The biomes Structures Expanded adds, on the ground and under it: what each is "
                + "like, and the structures, mobs and plants in it.", List.of(
                Chapter.topics("Ground", new ItemStack(Items.GRASS_BLOCK), null, GROUND.stream().map(biome -> topic(biome, structures, true)).toList()),
                Chapter.topics("Underground", new ItemStack(Items.DRIPSTONE_BLOCK), null, UNDERGROUND.stream().map(biome -> topic(biome, structures, false)).toList())));
    }

    private static Topic topic(Biome biome, Map<StructureBookEntries.Entry, List<String>> biomesOf, boolean ground) {
        String structures = biomesOf.entrySet().stream().filter(entry -> entry.getValue().stream().anyMatch(biome.ids()::contains) || ground && entry.getValue().contains(EVERY_BIOME))
                .map(entry -> entry.getKey().name()).distinct().collect(Collectors.joining(", "));
        List<Fact> facts = new ArrayList<>(List.of(BookParts.text(biome.about()), fact("Structures", structures.isEmpty() ? "None of ours." : structures + "."),
                fact("Mobs", biome.mobs())));
        if (biome.found() != null) {
            facts.add(fact("Also Found", biome.found()));
        }
        return BookParts.item(biome.name(), List.of(new ItemStack(biome.icon())), facts, null, List.of());
    }
}
