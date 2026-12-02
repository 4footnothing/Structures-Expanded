package fourfootnothing.structuresexpanded.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Chapter;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Fact;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Topic;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// The Book of Exploration's Structures: Underground / Ground (its own list of kinds) / Air / Water, a page per structure (StructureBookEntries):
// its biomes and Y levels (read from the structure's file), what holds its loot, its special loot and its mobs.
final class ExplorationBookStructures {

    private static final String SURFACE = "Surface (63 and up)", SEA_LEVEL = "63 (sea level)", UNDERGROUND = "Underground, its top level with the surface";
    private static final Map<String, String> BIOME_TAGS = Map.of("#minecraft:is_overworld", "All Overworld biomes",
            "#minecraft:is_ocean", "All oceans", "#minecraft:is_nether", "All Nether biomes");
    private static final List<String> SOURCES = List.of("Chest", "Barrel", "Mob Drops", "Trading"); // where loot comes from, not what it is

    private ExplorationBookStructures() {
    }

    static Chapter chapter() {
        return Chapter.of("Structures", new ItemStack(Items.STONE_BRICKS), "Every structure Structures Expanded adds: the biomes and heights it "
                + "generates at, what holds its loot, anything special in it, and the mobs inside.", List.of(
                group("Underground", Items.SPAWNER, StructureBookEntries.UNDERGROUND),
                Chapter.of("Ground", new ItemStack(Items.GRASS_BLOCK), null, List.of(part("Towers", StructureBookEntries.TOWERS),
                        part("Watchtowers", StructureBookEntries.WATCHTOWERS), part("Outposts", StructureBookEntries.OUTPOSTS), part("Wells", StructureBookEntries.WELLS),
                        part("Tents", StructureBookEntries.TENTS), part("Homes", StructureBookEntries.HOMES), part("Nature's Followers", StructureBookEntries.NATURES_FOLLOWERS),
                        part("Monuments", StructureBookEntries.MONUMENTS), part("Ruins", StructureBookEntries.RUINS))),
                group("Air", Items.FEATHER, StructureBookEntries.AIR),
                group("Water", Items.WATER_BUCKET, StructureBookEntries.WATER)));
    }

    private static Chapter group(String name, net.minecraft.item.Item icon, List<StructureBookEntries.Entry> entries) {
        return Chapter.topics(name, new ItemStack(icon), null, entries.stream().map(ExplorationBookStructures::topic).toList());
    }

    private static Chapter part(String name, List<StructureBookEntries.Entry> entries) {
        return group(name, entries.getFirst().icon(), entries);
    }

    private static Topic topic(StructureBookEntries.Entry entry) {
        List<String> loot = Arrays.stream(entry.loot().split(", ")).toList();
        List<String> sources = loot.stream().filter(part -> SOURCES.stream().anyMatch(part::startsWith)).toList();
        List<String> special = loot.stream().filter(part -> !sources.contains(part) && !part.equals("None")).toList();
        List<Fact> facts = List.of(BookParts.fact("Biomes", biomes(entry.id())), BookParts.fact("Y Level", levels(entry.id())),
                BookParts.fact("Loot From", sources.isEmpty() ? "None" : String.join(", ", sources)),
                BookParts.fact("Special Loot", special.isEmpty() ? "None" : String.join(", ", special)), BookParts.fact("Mobs", entry.mobs()));
        return BookParts.item(entry.name(), List.of(new ItemStack(entry.icon())), facts, null, List.of());
    }

    // A structure's biome ids as its file lists them (a tag stays a #tag).
    static List<String> biomeIds(String id) {
        JsonElement biomes = BookData.read("worldgen/structure/" + id).get("biomes");
        return biomes == null ? List.of() : (biomes.isJsonArray() ? biomes.getAsJsonArray().asList() : List.of(biomes)).stream().map(JsonElement::getAsString).toList();
    }

    // A structure's biomes as the game names them; a whole biome tag gets a short name.
    private static String biomes(String id) {
        List<String> ids = biomeIds(id);
        return ids.isEmpty() ? "Unknown" : ids.stream().map(ExplorationBookStructures::biomeName).distinct().collect(Collectors.joining(", ")); // the Lush Tops copies share one name
    }

    // start_height from the structure's file (a parade's balloons also spread by "vertical"). Without one it sits on the terrain, which sets
    // no fixed upper limit; projected from a start_height of 0 it sits on the sea.
    private static String levels(String id) {
        JsonObject structure = BookData.read("worldgen/structure/" + id);
        if (!structure.has("start_height")) {
            return structure.has("step") && structure.get("step").getAsString().equals("underground_structures") ? UNDERGROUND : SURFACE;
        }
        if (structure.has("project_start_to_heightmap")) {
            return SEA_LEVEL;
        }
        JsonObject start = structure.getAsJsonObject("start_height");
        if (start.has("above_bottom")) {
            return String.valueOf(start.get("above_bottom").getAsInt()); // both are in the Nether, whose bottom is 0
        }
        if (start.has("absolute")) {
            return String.valueOf(start.get("absolute").getAsInt());
        }
        int spread = structure.has("vertical") ? structure.get("vertical").getAsInt() : 0;
        return start.getAsJsonObject("min_inclusive").get("absolute").getAsInt() - spread + " to " + (start.getAsJsonObject("max_inclusive").get("absolute").getAsInt() + spread);
    }

    static String biomeName(String biome) {
        return biome.startsWith("#") ? BIOME_TAGS.getOrDefault(biome, biome) : Text.translatable(Identifier.of(biome).toTranslationKey("biome")).getString();
    }
}
