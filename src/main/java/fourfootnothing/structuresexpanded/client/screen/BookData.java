package fourfootnothing.structuresexpanded.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.StructureBossDrops;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Grid;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Page;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Part;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Row;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Step;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Unlock;
import fourfootnothing.structuresexpanded.enchant.LevelFiveBooks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

// The Book of Exploration's readers: recipes (crafting grids, furnace and stonecutter steps), loot tables and advancements straight from
// the mod's data files, so the book can't fall behind them.
final class BookData {

    private static final Map<String, Text[]> ADVANCEMENTS = new HashMap<>(); // path -> title, description

    private BookData() {
    }

    // A recipe from the mod's recipe file as a page; advancement = what unlocks it (null = nothing), note under it.
    static Page recipe(RegistryWrapper.WrapperLookup registries, String id, @Nullable String advancement, @Nullable String note) {
        JsonObject json = read("recipe/" + id);
        ItemStack result = json.has("result") ? stack(registries, json.get("result")) : ItemStack.EMPTY;
        List<Part> parts = new ArrayList<>();
        String type = json.has("type") ? json.get("type").getAsString() : "";
        if (type.endsWith("smelting") || type.endsWith("blasting") || type.endsWith("stonecutting")) {
            ItemStack in = ingredient(registries, json.get("ingredient")).getFirst();
            Item station = type.endsWith("smelting") ? Items.FURNACE : type.endsWith("blasting") ? Items.BLAST_FURNACE : Items.STONECUTTER;
            parts.add(new Step(in, "in", new ItemStack(station), result, null));
        } else {
            parts.add(new Grid(grid(registries, json), result));
        }
        if (note != null) {
            parts.add(BookParts.text(note));
        }
        parts.add(new Unlock(advancement == null ? List.of() : List.of(advancement)));
        return new Page(name(result), parts);
    }

    static Page recipe(RegistryWrapper.WrapperLookup registries, String id, @Nullable String advancement) {
        return recipe(registries, id, advancement, null);
    }

    static Page recipe(RegistryWrapper.WrapperLookup registries, String id) {
        return recipe(registries, id, null, null);
    }

    static ItemStack recipeResult(RegistryWrapper.WrapperLookup registries, String id) {
        JsonObject json = read("recipe/" + id);
        return json.has("result") ? stack(registries, json.get("result")) : ItemStack.EMPTY;
    }

    private static List<List<ItemStack>> grid(RegistryWrapper.WrapperLookup registries, JsonObject json) {
        List<List<ItemStack>> grid = new ArrayList<>(Collections.nCopies(9, List.of()));
        if (json.has("pattern")) {
            JsonObject key = json.getAsJsonObject("key");
            List<JsonElement> rows = json.getAsJsonArray("pattern").asList();
            for (int row = 0; row < Math.min(3, rows.size()); row++) {
                String line = rows.get(row).getAsString();
                for (int column = 0; column < Math.min(3, line.length()); column++) {
                    JsonElement ingredient = key.get(String.valueOf(line.charAt(column)));
                    if (ingredient != null) {
                        grid.set(row * 3 + column, ingredient(registries, ingredient));
                    }
                }
            }
        } else if (json.has("ingredients")) {
            List<JsonElement> ingredients = json.getAsJsonArray("ingredients").asList();
            for (int i = 0; i < Math.min(9, ingredients.size()); i++) {
                grid.set(i, ingredient(registries, ingredients.get(i)));
            }
        }
        return grid;
    }

    // An ingredient's choices: an item id, a #tag, a list of those, or a Fabric components ingredient (base + components).
    static List<ItemStack> ingredient(RegistryWrapper.WrapperLookup registries, JsonElement json) {
        if (json.isJsonArray()) {
            return json.getAsJsonArray().asList().stream().flatMap(choice -> ingredient(registries, choice).stream()).toList();
        }
        if (json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject(), stack = new JsonObject();
            stack.add("id", object.get("base"));
            if (object.has("components")) {
                stack.add("components", object.get("components"));
            }
            return List.of(stack(registries, stack));
        }
        String id = json.getAsString();
        if (id.startsWith("#")) {
            TagKey<Item> tag = TagKey.of(RegistryKeys.ITEM, Identifier.of(id.substring(1)));
            return StreamSupport.stream(Registries.ITEM.iterateEntries(tag).spliterator(), false).map(ItemStack::new).toList();
        }
        return List.of(new ItemStack(Registries.ITEM.get(Identifier.of(id))));
    }

    static ItemStack stack(RegistryWrapper.WrapperLookup registries, JsonElement json) {
        return ItemStack.CODEC.parse(registries.getOps(JsonOps.INSTANCE), json).result().orElse(ItemStack.EMPTY);
    }

    static ItemStack json(RegistryWrapper.WrapperLookup registries, String stack) {
        return stack(registries, JsonParser.parseString(stack));
    }

    static ItemStack potion(RegistryEntry<Potion> potion) {
        return PotionContentsComponent.createStack(Items.POTION, potion);
    }

    static ItemStack book(RegistryWrapper.WrapperLookup registries, RegistryKey<Enchantment> enchantment, int level) {
        return LevelFiveBooks.book(registries, enchantment, level);
    }

    // An enchanted book is called after its enchantment; colours dropped so the title stays readable on the page.
    static Text name(ItemStack stack) {
        ItemEnchantmentsComponent stored = stack.getOrDefault(DataComponentTypes.STORED_ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
        Text name = stored.getEnchantmentEntries().stream().findFirst().map(entry -> Enchantment.getName(entry.getKey(), entry.getIntValue())).orElse(stack.getName());
        return Text.literal(name.getString());
    }

    // An advancement's title and description, read from its file.
    static Text[] advancement(String path) {
        return ADVANCEMENTS.computeIfAbsent(path, key -> {
            JsonObject display = read("advancement/" + key).getAsJsonObject("display");
            return display == null ? new Text[]{Text.literal(key), Text.empty()} : new Text[]{text(display.get("title")), text(display.get("description"))};
        });
    }

    private static Text text(@Nullable JsonElement json) {
        if (json == null || !json.isJsonObject()) {
            return Text.empty();
        }
        JsonObject object = json.getAsJsonObject();
        return object.has("translate") ? Text.translatable(object.get("translate").getAsString()) : Text.literal(object.has("text") ? object.get("text").getAsString() : "");
    }

    static List<Row> bossRows(List<StructureBossDrops.Shown> shown) {
        return shown.stream().map(drop -> new Row(List.of(drop.stack()), Text.literal(name(drop.stack()).getString() + ": "
                + (drop.chance() < 1 ? new DecimalFormat("0.#").format(drop.chance() * 100) + "%"
                : drop.min() == 0 && drop.max() == 1 ? "50%" : drop.min() == drop.max() ? String.valueOf(drop.min()) : drop.min() + "-" + drop.max())))).toList();
    }

    static Row row(ItemStack stack, String text) {
        return new Row(List.of(stack), Text.literal(text));
    }

    // One row per pool of a loot table: its item(s), how many and how likely (random chance conditions, empty entries, a 0-1 count); a single item
    // that may drop shows only its chance.
    static List<Row> lootRows(RegistryWrapper.WrapperLookup registries, String table) {
        List<Row> rows = new ArrayList<>();
        JsonObject json = read("loot_table/" + table);
        if (!json.has("pools")) {
            return rows;
        }
        for (JsonElement poolJson : json.getAsJsonArray("pools")) {
            JsonObject pool = poolJson.getAsJsonObject();
            List<JsonElement> all = pool.getAsJsonArray("entries").asList();
            List<JsonElement> entries = all.stream().filter(entry -> entry.getAsJsonObject().has("name")).toList(); // not minecraft:empty
            if (entries.isEmpty()) {
                continue;
            }
            List<ItemStack> stacks = entries.stream().map(entry -> lootStack(registries, entry.getAsJsonObject())).toList();
            double chance = entries.stream().mapToDouble(BookData::weight).sum() / all.stream().mapToDouble(BookData::weight).sum();
            for (JsonElement conditionJson : pool.has("conditions") ? pool.getAsJsonArray("conditions").asList() : List.<JsonElement>of()) {
                JsonObject condition = conditionJson.getAsJsonObject();
                switch (condition.get("condition").getAsString()) {
                    case "minecraft:random_chance" -> chance *= condition.get("chance").getAsDouble();
                    case "minecraft:random_chance_with_enchanted_bonus" -> chance *= condition.get("unenchanted_chance").getAsDouble(); // without Looting
                    default -> {
                    }
                }
            }
            String count = lootCount(entries.getFirst().getAsJsonObject());
            if (count.equals("0-1")) {
                chance /= 2;
                count = "";
            }
            String what = entries.size() > 1 ? "One of " + entries.size() : name(stacks.getFirst()).getString();
            String percent = chance < 1 ? new DecimalFormat("0.#").format(chance * 100) + "%" : "";
            String amount = String.join(", ", Stream.of(count.equals("1") && !percent.isEmpty() ? "" : count, percent).filter(part -> !part.isEmpty()).toList());
            rows.add(new Row(stacks, Text.literal(what + ": " + (amount.isEmpty() ? "1" : amount))));
        }
        return rows;
    }

    // A loot entry's item with what its set_enchantments / set_components functions give it.
    private static ItemStack lootStack(RegistryWrapper.WrapperLookup registries, JsonObject entry) {
        String id = entry.get("name").getAsString();
        JsonObject components = new JsonObject();
        for (JsonElement functionJson : entry.has("functions") ? entry.getAsJsonArray("functions").asList() : List.<JsonElement>of()) {
            JsonObject function = functionJson.getAsJsonObject();
            switch (function.get("function").getAsString()) {
                case "minecraft:set_enchantments" -> {
                    boolean book = id.equals("minecraft:book");
                    id = book ? "minecraft:enchanted_book" : id;
                    components.add(book ? "minecraft:stored_enchantments" : "minecraft:enchantments", function.get("enchantments"));
                }
                case "minecraft:set_components" -> function.getAsJsonObject("components").entrySet().forEach(component -> components.add(component.getKey(), component.getValue()));
                default -> {
                }
            }
        }
        JsonObject stack = new JsonObject();
        stack.addProperty("id", id);
        stack.add("components", components);
        return stack(registries, stack);
    }

    // A loot table's item by id, as that entry makes it (empty if it has none).
    static ItemStack lootItem(RegistryWrapper.WrapperLookup registries, String table, String id) {
        for (JsonElement pool : read("loot_table/" + table).getAsJsonArray("pools")) {
            for (JsonElement entry : pool.getAsJsonObject().getAsJsonArray("entries")) {
                if (entry.getAsJsonObject().has("name") && entry.getAsJsonObject().get("name").getAsString().equals(id)) {
                    return lootStack(registries, entry.getAsJsonObject());
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static double weight(JsonElement entry) {
        return entry.getAsJsonObject().has("weight") ? entry.getAsJsonObject().get("weight").getAsDouble() : 1;
    }

    // set_count as "n" or "min-max" ("" without one, i.e. 1).
    private static String lootCount(JsonObject entry) {
        for (JsonElement functionJson : entry.has("functions") ? entry.getAsJsonArray("functions").asList() : List.<JsonElement>of()) {
            JsonObject function = functionJson.getAsJsonObject();
            if (function.get("function").getAsString().equals("minecraft:set_count")) {
                JsonElement count = function.get("count");
                return count.isJsonPrimitive() ? count.getAsString() : count.getAsJsonObject().get("min").getAsInt() + "-" + count.getAsJsonObject().get("max").getAsInt();
            }
        }
        return "";
    }

    // A file from the mod's data folder (path without .json); empty if it's missing.
    static JsonObject read(String path) {
        String file = "/data/" + Structuresexpanded.MOD_ID + "/" + path + ".json";
        try (InputStream in = BookData.class.getResourceAsStream(file)) {
            if (in != null) {
                return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
        } catch (Exception e) {
            Structuresexpanded.LOGGER.error("Can't read {}", file, e);
            return new JsonObject();
        }
        Structuresexpanded.LOGGER.error("Missing {}", file);
        return new JsonObject();
    }
}
