package fourfootnothing.structuresexpanded.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fourfootnothing.structuresexpanded.item.StructuresBook;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The Book of Structures (layout from GuideBookScreen). Contents spread: title + intro, then Underground / Ground / Air / Water (Ground
// has its own list of parts), each a page per structure: its biomes and Y levels (read from the structure's file), loot and mobs. New structures: add an entry in StructureBookEntries.
public class StructuresBookScreen extends GuideBookScreen {

    private static final String INTRO = "Every structure Structures Expanded adds: the biomes it generates in, and any custom loot or mobs inside.";
    private static final String SURFACE = "Surface (63 and up)", SEA_LEVEL = "63 (sea level)";
    private static final Map<String, String> BIOME_TAGS = Map.of("#minecraft:is_overworld", "All Overworld biomes",
            "#minecraft:is_ocean", "All oceans", "#minecraft:is_nether", "All Nether biomes");

    private record Group(String name, ItemStack icon, List<StructureBookEntries.Entry> entries, List<Group> parts) {
        Group(String name, ItemStack icon, List<StructureBookEntries.Entry> entries) {
            this(name, icon, entries, List.of());
        }
    }

    private static final Group GROUND = new Group("Ground", new ItemStack(Items.GRASS_BLOCK), List.of(), List.of(part("Towers", StructureBookEntries.TOWERS),
            part("Watchtowers", StructureBookEntries.WATCHTOWERS), part("Outposts", StructureBookEntries.OUTPOSTS), part("Wells", StructureBookEntries.WELLS),
            part("Tents", StructureBookEntries.TENTS), part("Homes", StructureBookEntries.HOMES), part("Nature's Followers", StructureBookEntries.NATURES_FOLLOWERS),
            part("Monuments", StructureBookEntries.MONUMENTS), part("Ruins", StructureBookEntries.RUINS), part("Villager Cities", StructureBookEntries.CITIES)));

    private static final List<Group> GROUPS = List.of(
            new Group("Underground", new ItemStack(Items.SPAWNER), StructureBookEntries.UNDERGROUND),
            GROUND,
            new Group("Air", new ItemStack(Items.FEATHER), StructureBookEntries.AIR),
            new Group("Water", new ItemStack(Items.WATER_BUCKET), StructureBookEntries.WATER));

    private static Group part(String name, List<StructureBookEntries.Entry> entries) {
        return new Group(name, new ItemStack(entries.getFirst().icon()), entries);
    }

    @Nullable
    private Group group; // null = the contents spread
    private int spread;
    private Map<String, String> biomes; // structure id -> its biomes' names
    private Map<String, String> levels; // structure id -> the Y levels it starts at

    public StructuresBookScreen() {
        super(Text.translatable("item.structuresexpanded.book_of_structures"));
    }

    // Client side: using the book opens this screen.
    public static void register() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClient() && player.getStackInHand(hand).isOf(StructuresBook.ITEM)) {
                MinecraftClient.getInstance().setScreen(new StructuresBookScreen());
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });
    }

    @Override
    protected void init() {
        if (biomes == null) {
            biomes = Stream.concat(GROUPS.stream(), GROUND.parts().stream()).flatMap(choice -> choice.entries().stream()).map(StructureBookEntries.Entry::id).distinct()
                    .collect(Collectors.toMap(id -> id, StructuresBookScreen::biomes));
            levels = biomes.keySet().stream().collect(Collectors.toMap(id -> id, StructuresBookScreen::levels));
        }
        if (group != null) {
            arrows(spread > 0 ? () -> show(group, spread - 1) : () -> show(GROUND.parts().contains(group) ? GROUND : null, 0),
                    (spread + 1) * 2 < group.entries().size() ? () -> show(group, spread + 1) : null);
        }
    }

    private void show(@Nullable Group group, int spread) {
        this.group = group;
        this.spread = spread;
        clearAndInit();
    }

    @Override
    protected void drawPages(DrawContext context, int leftPage, int rightPage, int y, int mouseX, int mouseY) {
        if (group == null) {
            header(context, title, leftPage, y);
            paragraph(context, Text.literal(INTRO), leftPage, y + 24, INK);
            header(context, Text.literal("Contents"), rightPage, y);
            int row = y + 24;
            for (Group choice : GROUPS) {
                link(context, rightPage, row, choice.icon(), Text.literal(choice.name()), TITLE, mouseX, mouseY, () -> show(choice, 0));
                row += 22;
            }
            return;
        }
        if (group == GROUND) {
            header(context, Text.literal(group.name()), leftPage, y);
            List<Group> parts = group.parts();
            int half = (parts.size() + 1) / 2;
            for (int i = 0; i < parts.size(); i++) {
                Group part = parts.get(i);
                link(context, i < half ? leftPage : rightPage, y + 24 + i % half * 22, part.icon(), Text.literal(part.name()), TITLE, mouseX, mouseY, () -> show(part, 0));
            }
            return;
        }
        for (int side = 0; side < 2 && spread * 2 + side < group.entries().size(); side++) {
            page(context, group.entries().get(spread * 2 + side), side == 0 ? leftPage : rightPage, y);
        }
    }

    private void page(DrawContext context, StructureBookEntries.Entry entry, int x, int y) {
        header(context, Text.literal(entry.name()), x, y);
        context.drawItem(new ItemStack(entry.icon()), x + (TEXT_WIDTH - 16) / 2, y + 16);
        int at = field(context, "Biomes: ", biomes.get(entry.id()), x, y + 38);
        at = field(context, "Y Level: ", levels.get(entry.id()), x, at);
        at = field(context, "Loot: ", entry.loot(), x, at);
        field(context, "Mobs: ", entry.mobs(), x, at);
    }

    private int field(DrawContext context, String label, String value, int x, int y) {
        return paragraph(context, Text.empty().append(Text.literal(label).formatted(Formatting.BOLD)).append(value), x, y, INK) + 5;
    }

    // A structure's biomes as the game names them; a whole biome tag gets a short name.
    private static String biomes(String id) {
        JsonElement biomes = UtilityBookScreen.read("worldgen/structure/" + id).get("biomes");
        if (biomes == null) {
            return "Unknown";
        }
        return (biomes.isJsonArray() ? biomes.getAsJsonArray().asList() : List.of(biomes)).stream().map(JsonElement::getAsString)
                .map(StructuresBookScreen::biomeName).collect(Collectors.joining(", "));
    }

    // start_height from the structure's file (a parade's balloons also spread by "vertical"). Without one it sits on the terrain, which sets
    // no fixed upper limit; projected from a start_height of 0 it sits on the sea.
    private static String levels(String id) {
        JsonObject structure = UtilityBookScreen.read("worldgen/structure/" + id);
        if (!structure.has("start_height")) {
            return SURFACE;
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

    private static String biomeName(String biome) {
        return biome.startsWith("#") ? BIOME_TAGS.getOrDefault(biome, biome) : Text.translatable(Identifier.of(biome).toTranslationKey("biome")).getString();
    }
}
