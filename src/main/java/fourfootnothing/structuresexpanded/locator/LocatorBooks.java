package fourfootnothing.structuresexpanded.locator;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.command.DebugCommand;
import fourfootnothing.structuresexpanded.map.StructureMap;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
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
import net.minecraft.world.gen.chunk.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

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
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

// Items that list the 1-3 nearest structures of their kind (coordinates + distance; setting or /structuresexpanded locator). A book is known by its
// item, not its name, so a renamed book can't pass for one.
// The search replays structure placement (StructureMap.locate) ring by ring outwards on a background thread, so the server never stalls; spots
// where the book's structure can't start (its biome) are skipped without laying out the set's other structures, which took minutes (Dec 6).
// Fast Structure Search setting: each ring is checked on a few low-priority threads (a quarter of the cores: chunk generation and the client
// keep the rest) and checked spots are remembered until the server stops.
// All 11 are in the creative Tools & Utilities tab.
public class LocatorBooks {

    // id: its item and crafting recipe (data/structuresexpanded/recipe/<id>.json).
    private record Book(String name, String tag, String notFound, String id, Item item) {
    }

    private static final List<Book> BOOKS = List.of(
            book(Text.literal("Copper Temple Locator").formatted(Formatting.DARK_AQUA, Formatting.BOLD), "copper_temple_only", "No temple found nearby.", "copper_temple_locator"),
            book(Text.literal("Husks Hold Locator").formatted(Formatting.YELLOW), "husks_hold_only", "No husks hold found nearby.", "husks_hold_locator"),
            book(Text.literal("Mushroom House Locator").formatted(Formatting.RED), "mushroom_house_only", "No mushroom house found nearby.", "mushroom_house_locator"),
            book(Text.empty().append(Text.literal("Nether ").formatted(Formatting.DARK_RED)).append(Text.literal("Cage ").formatted(Formatting.GOLD))
                    .append(Text.literal("Locator").formatted(Formatting.DARK_RED)), "nether_cage_only", "No nether cage found nearby.", "nether_cage_locator"),
            book(Text.literal("Illager Camp Locator").formatted(Formatting.DARK_RED), "illager_camp_only", "No illager camp found nearby.", "illager_camp_locator"),
            book(Text.empty().append(Text.literal("Skeleton ").formatted(Formatting.RED)).append(Text.literal("Skull Locator").formatted(Formatting.DARK_AQUA)),
                    "skeleton_skull_only", "No skeleton skull found nearby.", "skeleton_skull_locator"),
            book(Text.literal("Villager Compound Locator").formatted(Formatting.GOLD), "villager_compound_only", "No villager compound found nearby.", "villager_compound_locator"),
            book(Text.literal("Witches Tree Locator").formatted(Formatting.GREEN), "witches_tree_only", "No witches tree found nearby.", "witches_tree_locator"),
            book(Text.literal("Ice Spire Locator").formatted(Formatting.AQUA, Formatting.BOLD), "ice_spire_only", "No ice spire found nearby.", "ice_spire_locator"),
            book(Text.literal("Graveyard Locator").formatted(Formatting.GRAY), "graveyard_only", "No graveyard found nearby.", "graveyard_locator"),
            book(Text.literal("Spiders Nest Locator").formatted(Formatting.DARK_PURPLE), "spider_tunnels_only", "No spiders nest found nearby.", "spider_tunnels_locator")
    );

    private static final int MAX_RADIUS = 8000; // blocks searched at most
    private static final int COOLDOWN = 40, SEARCH_HOLD = 72000; // greyed out while it searches (an hour at most), then the short cooldown
    private static final int RING_BATCH = 3; // rings checked together: a ring's few slow spots (layouts) kept the other threads idle
    // How far a structure's centre can lie from its ring slot's centre (the temple / spire slide to flat ground: search_radius + half the
    // build, diagonal) or past its start chunk (the others reach 32 blocks): a search only stops once nothing further out can come closer.
    private static final int SLOT_SLACK = 144, START_SLACK = 32;
    private static final AtomicReference<Search> SEARCHING = new AtomicReference<>(); // one search on the whole server at a time (each is heavy)

    // A running search: crouch + use the book cancels it; it also stops at the locator timeout (game rule, /structuresexpanded locator timeout).
    private static final class Search {
        final long started = System.currentTimeMillis(), deadline;
        final UUID owner;
        final String ownerName, bookName;
        volatile boolean cancelled;

        Search(int seconds, PlayerEntity player, Book book) {
            deadline = started + seconds * 1000L;
            owner = player.getUuid();
            ownerName = player.getName().getString();
            bookName = book.name();
        }

        boolean stopped() {
            return cancelled || timedOut();
        }

        boolean timedOut() {
            return System.currentTimeMillis() > deadline;
        }
    }
    private static final ForkJoinPool POOL = new ForkJoinPool(Math.max(1, Runtime.getRuntime().availableProcessors() / 4), pool -> {
        ForkJoinWorkerThread thread = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    }, null, false);

    // paths: the book's structures (a spot's result only says whether one of them is there)
    private record Spot(ServerWorld world, StructureSet set, long chunk, Set<String> paths) {
    }

    private static final Map<Spot, Optional<StructureMap.Found>> SEEN = new ConcurrentHashMap<>(); // placement never changes within a world

    private static Book book(Text title, String tag, String notFound, String id) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id(id));
        Item item = new Item(new Item.Settings().registryKey(key).maxCount(1)) {
            @Override
            public Text getName(ItemStack stack) {
                return title; // Settings can't colour an item's name
            }
        };
        return new Book(title.getString(), tag, notFound, id, item);
    }

    public static void register() {
        BOOKS.forEach(book -> Registry.register(Registries.ITEM, Structuresexpanded.id(book.id()), book.item()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            SEEN.clear();
            Search running = SEARCHING.getAndSet(null); // the next world's books mustn't wait for this one's search
            if (running != null) {
                running.cancelled = true;
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal(Structuresexpanded.MOD_ID)
                        .then(CommandManager.literal("locator").requires(source -> source.hasPermissionLevel(2))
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
                                }))
                                .then(CommandManager.literal("timeout").executes(context -> {
                                    int seconds = context.getSource().getServer().getGameRules().getInt(StructureSettings.LOCATOR_TIMEOUT);
                                    context.getSource().sendFeedback(() -> Text.literal("Locator books give up after " + seconds + " s"), false);
                                    return seconds;
                                }).then(CommandManager.argument("seconds", IntegerArgumentType.integer(5, 3600)).executes(context -> {
                                    int seconds = IntegerArgumentType.getInteger(context, "seconds");
                                    MinecraftServer server = context.getSource().getServer();
                                    server.getGameRules().get(StructureSettings.LOCATOR_TIMEOUT).set(seconds, server);
                                    context.getSource().sendFeedback(() -> Text.literal("Locator books now give up after " + seconds + " s"), true);
                                    return seconds;
                                }))))));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> BOOKS.forEach(book -> entries.add(book.item())));
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (hand != Hand.MAIN_HAND) {
                return ActionResult.PASS;
            }
            ItemStack stack = player.getStackInHand(hand);
            Book book = BOOKS.stream().filter(b -> stack.isOf(b.item())).findFirst().orElse(null);
            if (book == null) {
                return ActionResult.PASS;
            }
            if (!(world instanceof ServerWorld serverWorld) || !(player instanceof ServerPlayerEntity serverPlayer)) {
                return ActionResult.SUCCESS;
            }
            Search search = new Search(serverWorld.getGameRules().getInt(StructureSettings.LOCATOR_TIMEOUT), player, book);
            Search running = SEARCHING.compareAndExchange(null, search);
            if (running != null && !running.owner.equals(player.getUuid())) {
                player.sendMessage(Text.literal(running.ownerName + "'s " + running.bookName + " is still searching: wait for it to finish").formatted(Formatting.GRAY), true);
                return ActionResult.SUCCESS;
            }
            if (running != null) {
                if (player.isSneaking()) {
                    running.cancelled = true; // the search thread stops at its next spot and lifts the cooldown
                    player.sendMessage(Text.literal("Search cancelled.").formatted(Formatting.GRAY), true);
                } else {
                    player.sendMessage(Text.literal("Still searching... (crouch to cancel)").formatted(Formatting.GRAY), true);
                }
                return ActionResult.SUCCESS;
            }
            player.getItemCooldownManager().set(stack, SEARCH_HOLD);
            player.sendMessage(Text.literal("Searching...").formatted(Formatting.GRAY), true);
            search(serverWorld, serverPlayer, book, search);
            return ActionResult.SUCCESS;
        });
    }

    // Every book's id (e.g. "copper_temple_locator").
    public static List<String> ids() {
        return BOOKS.stream().map(Book::id).toList();
    }

    // A book by its id (Lancaster sells them).
    public static Optional<ItemStack> stack(String id) {
        return BOOKS.stream().filter(book -> book.id().equals(id)).findFirst().map(book -> new ItemStack(book.item()));
    }

    private static void search(ServerWorld world, ServerPlayerEntity player, Book book, Search search) {
        TagKey<Structure> tag = TagKey.of(RegistryKeys.STRUCTURE, Identifier.of(Structuresexpanded.MOD_ID, book.tag()));
        Set<String> paths = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getOrThrow(tag).stream()
                .flatMap(entry -> entry.getKey().stream()).map(key -> key.getValue().getPath()).collect(Collectors.toSet());
        StructurePlacementCalculator calculator = world.getChunkManager().getStructurePlacementCalculator();
        List<StructureSet> sets = calculator.getStructureSets().stream().map(RegistryEntry::value)
                .filter(set -> (set.placement() instanceof RandomSpreadStructurePlacement || set.placement() instanceof ConcentricRingsStructurePlacement)
                        && set.structures().stream().anyMatch(entry -> entry.structure().getKey().map(key -> paths.contains(key.getValue().getPath())).orElse(false)))
                .toList();
        BlockPos from = player.getBlockPos();
        UUID id = player.getUuid();
        MinecraftServer server = world.getServer();
        int results = world.getGameRules().getInt(StructureSettings.LOCATOR_RESULTS);
        boolean fast = world.getGameRules().getBoolean(StructureSettings.FAST_SEARCH);
        Thread thread = new Thread(() -> {
            List<StructureMap.Found> found = List.of();
            boolean broke = false;
            try {
                found = nearest(world, calculator, sets, paths, from, results, fast, search);
            } catch (RuntimeException | StackOverflowError e) { // still reported below, so the book isn't greyed out for the hour
                Structuresexpanded.LOGGER.error("Locator book search failed", e);
                broke = true;
            } finally {
                SEARCHING.compareAndSet(search, null);
            }
            List<StructureMap.Found> result = found;
            boolean failed = broke;
            long took = System.currentTimeMillis() - search.started;
            boolean gaveUp = !search.cancelled && search.timedOut();
            server.execute(() -> {
                ServerPlayerEntity online = server.getPlayerManager().getPlayer(id);
                if (online != null) {
                    online.getItemCooldownManager().set(new ItemStack(book.item()), COOLDOWN);
                    DebugCommand.report(online.getCommandSource(), book.name() + " search" + (search.cancelled ? " (cancelled)" : gaveUp ? " (gave up)" : ""), took);
                    if (search.cancelled) {
                        return;
                    }
                    if (failed) { // not "none found": there may well be one
                        online.sendMessage(Text.literal("Search failed (see the log)").formatted(Formatting.RED), true);
                        return;
                    }
                    if (gaveUp && result.isEmpty()) {
                        online.sendMessage(Text.literal("Gave up after " + took / 1000 + " s: " + book.notFound()), true);
                        return;
                    }
                    report(online, book, result, from);
                }
            });
        }, "Locator book");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    // Candidate cells ring by ring around the player; a ring is skipped once `results` are found closer than anything in it could be.
    private static List<StructureMap.Found> nearest(ServerWorld world, StructurePlacementCalculator calculator, List<StructureSet> sets, Set<String> paths, BlockPos from,
                                                    int results, boolean fast, Search search) {
        long seed = calculator.getStructureSeed();
        List<StructureMap.Found> found = new ArrayList<>();
        Comparator<StructureMap.Found> byDistance = Comparator.comparingDouble(f -> distance(from, f));
        for (StructureSet set : sets) {
            if (search.stopped()) {
                break; // cancelled or past the timeout: what was found so far
            }
            Function<ChunkPos, StructureMap.Found> check = chunk -> search.stopped() ? null
                    : fast ? remembered(world, calculator, set, chunk, paths) : locate(world, calculator, set, chunk, paths);
            if (set.placement() instanceof ConcentricRingsStructurePlacement rings) { // a set number per world (Copper Temple, ice spire): every slot nearest first, no MAX_RADIUS
                List<ChunkPos> slots = new ArrayList<>(calculator.getPlacementPositions(rings));
                slots.sort(Comparator.comparingDouble(chunk -> Math.hypot(chunk.getCenterX() - from.getX(), chunk.getCenterZ() - from.getZ())));
                for (ChunkPos slot : slots) {
                    if (search.stopped() || found.size() >= results && Math.hypot(slot.getCenterX() - from.getX(), slot.getCenterZ() - from.getZ()) - SLOT_SLACK > distance(from, found.get(results - 1))) {
                        break;
                    }
                    StructureMap.Found result = check.apply(slot);
                    if (result != null && paths.contains(result.id())) {
                        found.add(result);
                        found.sort(byDistance);
                    }
                }
                continue;
            }
            RandomSpreadStructurePlacement placement = (RandomSpreadStructurePlacement) set.placement();
            int spacing = placement.getSpacing(), cellBlocks = spacing * 16;
            int cellX = Math.floorDiv(from.getX() >> 4, spacing), cellZ = Math.floorDiv(from.getZ() >> 4, spacing);
            int last = MAX_RADIUS / cellBlocks + 1, batch = fast ? RING_BATCH : 1;
            for (int ring = 0; ring <= last; ring += batch) {
                if (search.stopped() || found.size() >= results && (ring - 1) * cellBlocks - START_SLACK > distance(from, found.get(results - 1))) {
                    break;
                }
                List<ChunkPos> cells = new ArrayList<>();
                for (int r = ring; r < ring + batch && r <= last; r++) {
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            if (Math.max(Math.abs(dx), Math.abs(dz)) == r) {
                                cells.add(placement.getStartChunk(seed, (cellX + dx) * spacing, (cellZ + dz) * spacing));
                            }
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

    // locate, remembered per world + set + chunk + book.
    @Nullable
    private static StructureMap.Found remembered(ServerWorld world, StructurePlacementCalculator calculator, StructureSet set, ChunkPos chunk, Set<String> paths) {
        Spot spot = new Spot(world, set, chunk.toLong(), paths);
        Optional<StructureMap.Found> result = SEEN.get(spot);
        if (result == null) {
            result = Optional.ofNullable(locate(world, calculator, set, chunk, paths));
            if (world.getServer().isRunning()) { // a search outliving its server mustn't keep that world in memory
                SEEN.put(spot, result);
            }
        }
        return result.orElse(null);
    }

    @Nullable
    private static StructureMap.Found locate(ServerWorld world, StructurePlacementCalculator calculator, StructureSet set, ChunkPos chunk, Set<String> paths) {
        try {
            return StructureMap.locate(world, calculator, set, chunk, paths::contains);
        } catch (RuntimeException e) {
            return StructureMap.locate(world, calculator, set, chunk, paths::contains); // a template cache filling up on another thread: once more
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
