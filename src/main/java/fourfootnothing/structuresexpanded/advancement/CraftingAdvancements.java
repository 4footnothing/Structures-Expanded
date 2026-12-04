package fourfootnothing.structuresexpanded.advancement;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.StonecuttingRecipe;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.stat.StatHandler;
import net.minecraft.stat.Stats;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

// Wood Worker and Stone Mason: one criterion per kind of block, granted once the player has crafted any item of that kind (Stats.CRAFTED
// counts the crafting table, stonecutter and smithing table), so dark oak stairs or stone stairs are "stairs" for good. Wood kinds come
// from the item tags; stone kinds are what the stonecutter makes, sorted by name. Checked every second; worked out again after /reload.
// Can't Cut Anymore: every stonecutter output (vanilla's and ours), one criterion per item, by name.
// Keep On Carving: the same wood kinds (not chest / crafting table: any planks make them) for each wood (a planks item's name), "oak_stairs".
public final class CraftingAdvancements {

    private static final String WOOD_WORKER = "collection/wood_worker", STONE_MASON = "ore/stone_mason", KEEP_ON_CARVING = "collection/keep_on_carving",
            CANT_CUT = "ore/cant_cut_anymore";
    private static final int INTERVAL = 20;
    private static Map<String, List<Item>> wood, stone, carving, cutter; // null until the server's tags and recipes are in

    private CraftingAdvancements() {
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(CraftingAdvancements::build);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> build(server));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % INTERVAL == INTERVAL / 2 && wood != null) {
                server.getPlayerManager().getPlayerList().forEach(CraftingAdvancements::check);
            }
        });
    }

    private static void check(ServerPlayerEntity player) {
        StatHandler stats = player.getStatHandler();
        grant(player, WOOD_WORKER, wood, stats);
        grant(player, STONE_MASON, stone, stats);
        grant(player, KEEP_ON_CARVING, carving, stats);
        grant(player, CANT_CUT, cutter, stats);
    }

    private static void grant(ServerPlayerEntity player, String path, Map<String, List<Item>> kinds, StatHandler stats) {
        if (ProgressAdvancements.done(player, path)) {
            return;
        }
        kinds.forEach((kind, items) -> {
            if (items.stream().anyMatch(item -> stats.getStat(Stats.CRAFTED.getOrCreateStat(item)) > 0)) {
                ProgressAdvancements.grant(player, path, kind);
            }
        });
    }

    private static void build(MinecraftServer server) {
        Map<String, List<Item>> woods = new LinkedHashMap<>();
        woods.put("planks", items(ItemTags.PLANKS).toList());
        woods.put("wood", items(ItemTags.LOGS).filter(item -> {
            String path = Registries.ITEM.getId(item).getPath();
            return path.endsWith("_wood") || path.endsWith("_hyphae"); // bark blocks, made from logs
        }).toList());
        woods.put("stairs", items(ItemTags.WOODEN_STAIRS).toList());
        woods.put("slab", items(ItemTags.WOODEN_SLABS).toList());
        woods.put("fence", items(ItemTags.WOODEN_FENCES).toList());
        woods.put("fence_gate", items(ItemTags.FENCE_GATES).toList());
        woods.put("door", items(ItemTags.WOODEN_DOORS).toList());
        woods.put("trapdoor", items(ItemTags.WOODEN_TRAPDOORS).toList());
        woods.put("button", items(ItemTags.WOODEN_BUTTONS).toList());
        woods.put("pressure_plate", items(ItemTags.WOODEN_PRESSURE_PLATES).toList());
        woods.put("sign", items(ItemTags.SIGNS).toList());
        woods.put("hanging_sign", items(ItemTags.HANGING_SIGNS).toList());
        List<Item> chestBoats = items(ItemTags.CHEST_BOATS).toList();
        woods.put("boat", items(ItemTags.BOATS).filter(item -> !chestBoats.contains(item)).toList());
        woods.put("chest_boat", chestBoats);
        woods.put("chest", List.of(Items.CHEST));
        woods.put("crafting_table", List.of(Items.CRAFTING_TABLE));
        Map<String, List<Item>> stones = new LinkedHashMap<>(), cut = new LinkedHashMap<>();
        for (var recipe : server.getRecipeManager().values()) {
            if (recipe.value() instanceof StonecuttingRecipe cutting) {
                Item item = cutting.craft(new SingleStackRecipeInput(ItemStack.EMPTY), server.getRegistryManager()).getItem();
                String kind = stoneKind(Registries.ITEM.getId(item).getPath());
                cut.put(Registries.ITEM.getId(item).getPath(), List.of(item));
                if (kind != null) {
                    stones.computeIfAbsent(kind, k -> new ArrayList<>()).add(item);
                }
            }
        }
        List<String> woodNames = items(ItemTags.PLANKS).map(item -> Registries.ITEM.getId(item).getPath()).filter(path -> path.endsWith("_planks"))
                .map(path -> path.substring(0, path.length() - "_planks".length())).toList();
        Map<String, List<Item>> carved = new LinkedHashMap<>();
        woods.forEach((kind, items) -> items.forEach(item -> {
            String path = Registries.ITEM.getId(item).getPath().replaceFirst("^stripped_", "");
            woodNames.stream().filter(name -> path.startsWith(name + "_")).max(Comparator.comparingInt(String::length)) // dark_oak, not oak
                    .ifPresent(name -> carved.computeIfAbsent(name + "_" + kind, k -> new ArrayList<>()).add(item));
        }));
        wood = woods;
        stone = stones;
        carving = carved;
        cutter = cut;
        ProgressAdvancements.checkCriteria(server, KEEP_ON_CARVING, carved.keySet());
        ProgressAdvancements.checkCriteria(server, CANT_CUT, cut.keySet());
    }

    // The stonecutter's block kinds (the criteria of ore/stone_mason), by the item's name: shape first, then the finish.
    static String stoneKind(String path) {
        return path.endsWith("_stairs") ? "stairs" : path.endsWith("_slab") ? "slab" : path.endsWith("_wall") ? "wall"
                : path.contains("chiseled_") ? "chiseled" : path.contains("cut_") ? "cut" : path.endsWith("_tiles") ? "tiles"
                : path.endsWith("bricks") ? "bricks" : path.startsWith("polished_") ? "polished" : path.endsWith("_pillar") ? "pillar"
                : path.endsWith("grate") ? "grate" : null;
    }

    private static Stream<Item> items(TagKey<Item> tag) {
        return StreamSupport.stream(Registries.ITEM.iterateEntries(tag).spliterator(), false).map(RegistryEntry::value);
    }
}
