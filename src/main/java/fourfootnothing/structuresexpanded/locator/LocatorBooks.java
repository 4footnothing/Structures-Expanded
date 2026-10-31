package fourfootnothing.structuresexpanded.locator;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.serialization.JsonOps;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.command.DebugCommand;
import fourfootnothing.structuresexpanded.map.StructureMap;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureSet;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ForkJoinPool;
import java.util.function.Function;
import java.util.stream.Collectors;

// Renamed book-and-quills that list the 1-3 nearest structures of their kind (coordinates + distance; setting or /structuresexpanded locator).
// The search replays structure placement (StructureMap.locate) ring by ring outwards on a background thread, so the server never stalls.
// Fast Structure Search setting: each ring is checked on several threads and checked spots are remembered until the server stops.
// All 8 are in the creative Tools & Utilities tab.
public class LocatorBooks {

    // recipe: its crafting recipe (data/structuresexpanded/recipe/<recipe>.json), whose result is also the creative tab's copy.
    private record Book(String name, String tag, String notFound, String recipe) {
    }

    private static final List<Book> BOOKS = List.of(
            new Book("Copper Temple Locator", "copper_temple_only", "No temple found nearby.", "copper_temple_locator"),
            new Book("Husks Hold Locator", "husks_hold_only", "No husks hold found nearby.", "husks_hold_locator"),
            new Book("Mushroom House Locator", "mushroom_house_only", "No mushroom house found nearby.", "mushroom_house_locator"),
            new Book("Nether Cage Locator", "nether_cage_only", "No nether cage found nearby.", "nether_cage_locator"),
            new Book("Illager Camp Locator", "illager_camp_only", "No illager camp found nearby.", "illager_camp_locator"),
            new Book("Skeleton Skull Locator", "skeleton_skull_only", "No skeleton skull found nearby.", "skeleton_skull_locator"),
            new Book("Villager Compound Locator", "villager_compound_only", "No villager compound found nearby.", "villager_compound_locator"),
            new Book("Witches Tree Locator", "witches_tree_only", "No witches tree found nearby.", "witches_tree_locator")
    );

    private static final int MAX_RADIUS = 8000; // blocks searched at most
    private static final int COOLDOWN = 40;
    private static final Set<UUID> SEARCHING = ConcurrentHashMap.newKeySet(); // one search per player at a time
    private static final ForkJoinPool POOL = new ForkJoinPool(Math.max(1, Runtime.getRuntime().availableProcessors() - 2));

    private record Spot(ServerWorld world, StructureSet set, long chunk) {
    }

    private static final Map<Spot, Optional<StructureMap.Found>> SEEN = new ConcurrentHashMap<>(); // placement never changes within a world

    public static void register() {
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> SEEN.clear());
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal(Structuresexpanded.MOD_ID).requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("locator")
                                .executes(context -> {
                                    int results = context.getSource().getServer().getGameRules().getInt(StructureSettings.LOCATOR_RESULTS);
                                    context.getSource().sendFeedback(() -> Text.literal("Locator books list the nearest " + results + " structures"), false);
                                    return results;
                                })
                                .then(CommandManager.argument("results", IntegerArgumentType.integer(1, 3)).executes(context -> {
                                    int results = IntegerArgumentType.getInteger(context, "results");
                                    MinecraftServer server = context.getSource().getServer();
                                    server.getGameRules().get(StructureSettings.LOCATOR_RESULTS).set(results, server);
                                    context.getSource().sendFeedback(() -> Text.literal("Locator books now list the nearest " + results + " structures"), true);
                                    return results;
                                })))));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
            RegistryWrapper.WrapperLookup registries = entries.getContext().lookup();
            BOOKS.forEach(book -> creativeStack(registries, book).ifPresent(entries::add));
        });
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (hand != Hand.MAIN_HAND) {
                return ActionResult.PASS;
            }
            ItemStack stack = player.getStackInHand(hand);
            if (!stack.isOf(Items.WRITABLE_BOOK)) {
                return ActionResult.PASS;
            }
            String name = stack.getOrDefault(DataComponentTypes.CUSTOM_NAME, Text.empty()).getString();
            Book book = BOOKS.stream().filter(b -> b.name().equals(name)).findFirst().orElse(null);
            if (book == null) {
                return ActionResult.PASS;
            }
            if (!(world instanceof ServerWorld serverWorld) || !(player instanceof ServerPlayerEntity serverPlayer)) {
                return ActionResult.SUCCESS;
            }
            if (!SEARCHING.add(player.getUuid())) {
                player.sendMessage(Text.literal("Still searching...").formatted(Formatting.GRAY), true);
                return ActionResult.SUCCESS;
            }
            player.getItemCooldownManager().set(stack, COOLDOWN);
            player.sendMessage(Text.literal("Searching...").formatted(Formatting.GRAY), true);
            search(serverWorld, serverPlayer, book);
            return ActionResult.SUCCESS;
        });
    }

    // Every book's recipe name (e.g. "copper_temple_locator").
    public static List<String> recipes() {
        return BOOKS.stream().map(Book::recipe).toList();
    }

    // A book by its recipe name, as the recipe makes it (Lancaster sells them).
    public static Optional<ItemStack> stack(RegistryWrapper.WrapperLookup registries, String recipe) {
        return BOOKS.stream().filter(book -> book.recipe().equals(recipe)).findFirst().flatMap(book -> creativeStack(registries, book));
    }

    // The book exactly as its recipe makes it (name, colours, model), read from the recipe file in the mod.
    private static Optional<ItemStack> creativeStack(RegistryWrapper.WrapperLookup registries, Book book) {
        String path = "/data/" + Structuresexpanded.MOD_ID + "/recipe/" + book.recipe() + ".json";
        try (InputStream in = LocatorBooks.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("missing");
            }
            JsonElement result = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject().get("result");
            return ItemStack.CODEC.parse(registries.getOps(JsonOps.INSTANCE), result)
                    .resultOrPartial(error -> Structuresexpanded.LOGGER.error("Bad locator book recipe {}: {}", path, error));
        } catch (IOException | RuntimeException e) {
            Structuresexpanded.LOGGER.error("Can't read locator book recipe {}", path, e);
            return Optional.empty();
        }
    }

    private static void search(ServerWorld world, ServerPlayerEntity player, Book book) {
        TagKey<Structure> tag = TagKey.of(RegistryKeys.STRUCTURE, Identifier.of(Structuresexpanded.MOD_ID, book.tag()));
        Set<String> paths = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getOrThrow(tag).stream()
                .flatMap(entry -> entry.getKey().stream()).map(key -> key.getValue().getPath()).collect(Collectors.toSet());
        StructurePlacementCalculator calculator = world.getChunkManager().getStructurePlacementCalculator();
        List<StructureSet> sets = calculator.getStructureSets().stream().map(RegistryEntry::value)
                .filter(set -> set.placement() instanceof RandomSpreadStructurePlacement
                        && set.structures().stream().anyMatch(entry -> entry.structure().getKey().map(key -> paths.contains(key.getValue().getPath())).orElse(false)))
                .toList();
        BlockPos from = player.getBlockPos();
        UUID id = player.getUuid();
        MinecraftServer server = world.getServer();
        int results = world.getGameRules().getInt(StructureSettings.LOCATOR_RESULTS);
        boolean fast = world.getGameRules().getBoolean(StructureSettings.FAST_SEARCH);
        Thread thread = new Thread(() -> {
            List<StructureMap.Found> found = List.of();
            long started = System.currentTimeMillis();
            try {
                found = nearest(world, calculator, sets, paths, from, results, fast);
            } catch (RuntimeException e) {
                Structuresexpanded.LOGGER.error("Locator book search failed", e);
            } finally {
                SEARCHING.remove(id);
            }
            List<StructureMap.Found> result = found;
            long took = System.currentTimeMillis() - started;
            server.execute(() -> {
                ServerPlayerEntity online = server.getPlayerManager().getPlayer(id);
                if (online != null) {
                    DebugCommand.report(online.getCommandSource(), book.name() + " search", took);
                    report(online, book, result, from);
                }
            });
        }, "Locator book");
        thread.setDaemon(true);
        thread.start();
    }

    // Candidate cells ring by ring around the player; a ring is skipped once `results` are found closer than anything in it could be.
    private static List<StructureMap.Found> nearest(ServerWorld world, StructurePlacementCalculator calculator, List<StructureSet> sets, Set<String> paths, BlockPos from,
                                                    int results, boolean fast) {
        long seed = calculator.getStructureSeed();
        List<StructureMap.Found> found = new ArrayList<>();
        Comparator<StructureMap.Found> byDistance = Comparator.comparingDouble(f -> distance(from, f));
        for (StructureSet set : sets) {
            RandomSpreadStructurePlacement placement = (RandomSpreadStructurePlacement) set.placement();
            int spacing = placement.getSpacing(), cellBlocks = spacing * 16;
            int cellX = Math.floorDiv(from.getX() >> 4, spacing), cellZ = Math.floorDiv(from.getZ() >> 4, spacing);
            Function<ChunkPos, StructureMap.Found> check = chunk -> fast ? remembered(world, calculator, set, chunk) : locate(world, calculator, set, chunk);
            for (int ring = 0; ring <= MAX_RADIUS / cellBlocks + 1; ring++) {
                if (found.size() >= results && (ring - 1) * cellBlocks > distance(from, found.get(results - 1))) {
                    break;
                }
                List<ChunkPos> cells = new ArrayList<>();
                for (int dx = -ring; dx <= ring; dx++) {
                    for (int dz = -ring; dz <= ring; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) == ring) {
                            cells.add(placement.getStartChunk(seed, (cellX + dx) * spacing, (cellZ + dz) * spacing));
                        }
                    }
                }
                List<StructureMap.Found> ringFound = fast ? POOL.submit(() -> cells.parallelStream().map(check).filter(Objects::nonNull).toList()).join()
                        : cells.stream().map(check).filter(Objects::nonNull).toList();
                ringFound.stream().filter(result -> paths.contains(result.id()) && distance(from, result) <= MAX_RADIUS).forEach(found::add);
                found.sort(byDistance);
            }
        }
        return found.subList(0, Math.min(results, found.size()));
    }

    // locate, remembered per world + set + chunk (any of the set's structures, so books sharing a set reuse it too).
    @Nullable
    private static StructureMap.Found remembered(ServerWorld world, StructurePlacementCalculator calculator, StructureSet set, ChunkPos chunk) {
        Spot spot = new Spot(world, set, chunk.toLong());
        Optional<StructureMap.Found> result = SEEN.get(spot);
        if (result == null) {
            result = Optional.ofNullable(locate(world, calculator, set, chunk));
            SEEN.put(spot, result);
        }
        return result.orElse(null);
    }

    @Nullable
    private static StructureMap.Found locate(ServerWorld world, StructurePlacementCalculator calculator, StructureSet set, ChunkPos chunk) {
        try {
            return StructureMap.locate(world, calculator, set, chunk);
        } catch (RuntimeException e) {
            return StructureMap.locate(world, calculator, set, chunk); // a template cache filling up on another thread: once more
        }
    }

    private static double distance(BlockPos from, StructureMap.Found found) {
        return Math.hypot(found.x() - from.getX(), found.z() - from.getZ());
    }

    private static void report(ServerPlayerEntity player, Book book, List<StructureMap.Found> found, BlockPos from) {
        if (found.isEmpty()) {
            player.sendMessage(Text.of(book.notFound()), true);
            return;
        }
        player.sendMessage(Text.literal(book.name() + ": nearest " + found.size()).formatted(Formatting.GOLD), false);
        for (int i = 0; i < found.size(); i++) {
            StructureMap.Found f = found.get(i);
            player.sendMessage(Text.literal((i + 1) + ". X: " + f.x() + "  Z: " + f.z() + "  ")
                    .append(Text.literal("(" + Math.round(distance(from, f)) + " blocks)").formatted(Formatting.GRAY)), false);
        }
    }
}
