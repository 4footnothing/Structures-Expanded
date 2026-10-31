package fourfootnothing.structuresexpanded.map;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.command.DebugCommand;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureSet;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Predicate;

// /structuresexpanded map <mod | vanilla | all | group | structure> [size]: works out where structures generate in this world
// (size x size blocks around 0 0, default 50k) and writes an interactive HTML map (hover for the structure, filter by group or structure).
// mod = ours, vanilla = Minecraft's (shown as the "vanilla" section), all = both, to compare them.
// Uses the game's own placement: every candidate chunk of each structure set (stronghold rings too), its exclusion zones and frequency,
// the weighted pick with retries, and each structure's biome + terrain checks, so it matches real generation.
// It doesn't know about chunks that were already generated before a datapack change.
public class StructureMap {

    private static final int SIZE = 50_000, MIN_SIZE = 1_000, MAX_SIZE = 100_000; // side of the square around 0 0, in blocks
    private static final String MOD = "mod", VANILLA = "vanilla", ALL = "all";
    private static final AtomicBoolean RUNNING = new AtomicBoolean();

    public record Found(int x, int z, String id) {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal(Structuresexpanded.MOD_ID).requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("map")
                                .then(CommandManager.argument("filter", StringArgumentType.greedyString())
                                        .suggests((context, builder) -> {
                                            builder.suggest(MOD);
                                            builder.suggest(VANILLA);
                                            builder.suggest(ALL);
                                            structures(context.getSource().getRegistryManager()).forEach(path -> {
                                                builder.suggest(path);
                                                if (path.contains("/")) {
                                                    builder.suggest(group(path));
                                                }
                                            });
                                            return builder.buildFuture();
                                        })
                                        .executes(StructureMap::start)))));
    }

    private static int start(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        String input = StringArgumentType.getString(context, "filter").trim();
        // optional size as the last word ("all 20000"); structure names are never just digits
        int space = input.lastIndexOf(' ');
        boolean sized = space > 0 && input.substring(space + 1).matches("\\d{1,9}");
        String filter = sized ? input.substring(0, space).trim() : input;
        int size = sized ? Integer.parseInt(input.substring(space + 1)) : SIZE;
        if (size < MIN_SIZE || size > MAX_SIZE) {
            source.sendError(Text.literal("Map size must be " + MIN_SIZE + " to " + MAX_SIZE + " blocks"));
            return 0;
        }
        int radius = size / 2;
        if (structures(source.getRegistryManager()).stream().noneMatch(path -> matches(path, filter))) {
            source.sendError(Text.literal("No structure or group called \"" + filter + "\""));
            return 0;
        }
        if (!RUNNING.compareAndSet(false, true)) {
            source.sendError(Text.literal("A structure map is already being made"));
            return 0;
        }
        source.sendFeedback(() -> Text.literal("Mapping " + filter + " structures in " + (2 * radius) + " x " + (2 * radius) + " blocks..."), false);
        ServerWorld world = source.getWorld();
        Thread thread = new Thread(() -> {
            try {
                run(source, world, filter, radius);
            } catch (Exception e) {
                Structuresexpanded.LOGGER.error("Structure map failed", e);
                world.getServer().execute(() -> source.sendError(Text.literal("Structure map failed: " + e)));
            } finally {
                RUNNING.set(false);
            }
        }, "Structure map");
        thread.setDaemon(true);
        thread.start();
        DebugCommand.reportsLater();
        return 1;
    }

    private static void run(ServerCommandSource source, ServerWorld world, String filter, int radius) throws Exception {
        long started = System.currentTimeMillis();
        MinecraftServer server = world.getServer();
        StructurePlacementCalculator calculator = world.getChunkManager().getStructurePlacementCalculator();
        long seed = calculator.getStructureSeed();

        // Every candidate chunk of the structure sets that could hold a matching structure.
        List<Runnable> jobs = new ArrayList<>();
        ConcurrentLinkedQueue<Found> found = new ConcurrentLinkedQueue<>();
        AtomicInteger failures = new AtomicInteger();
        int minChunk = -radius >> 4, maxChunk = radius >> 4;
        for (RegistryEntry<StructureSet> set : calculator.getStructureSets()) {
            if (set.value().structures().stream().map(entry -> path(entry.structure())).noneMatch(path -> path != null && matches(path, filter))) {
                continue;
            }
            Consumer<ChunkPos> candidate = chunk -> {
                // frequency checked here already: mineshafts and buried treasure have a candidate in every chunk
                if (chunk.x < minChunk || chunk.x > maxChunk || chunk.z < minChunk || chunk.z > maxChunk
                        || !set.value().placement().shouldGenerate(calculator, chunk.x, chunk.z)) {
                    return;
                }
                jobs.add(() -> {
                    Found result = locate(world, calculator, set.value(), chunk);
                    if (result != null && result.id() != null && matches(result.id(), filter)) { // null: another mod's, in a vanilla set
                        found.add(result);
                    }
                });
            };
            if (set.value().placement() instanceof RandomSpreadStructurePlacement placement) {
                int spacing = placement.getSpacing();
                for (int cellX = Math.floorDiv(minChunk, spacing); cellX <= Math.floorDiv(maxChunk, spacing); cellX++) {
                    for (int cellZ = Math.floorDiv(minChunk, spacing); cellZ <= Math.floorDiv(maxChunk, spacing); cellZ++) {
                        candidate.accept(placement.getStartChunk(seed, cellX * spacing, cellZ * spacing));
                    }
                }
            } else if (set.value().placement() instanceof ConcentricRingsStructurePlacement rings) {
                calculator.getPlacementPositions(rings).forEach(candidate); // strongholds
            }
        }

        // Worldgen code is safe to run on several threads (the game does it for chunk generation).
        int threads = Math.max(1, Runtime.getRuntime().availableProcessors() - 2);
        ExecutorService pool = Executors.newFixedThreadPool(threads, runnable -> {
            Thread thread = new Thread(runnable, "Structure map worker");
            thread.setDaemon(true);
            return thread;
        });
        AtomicInteger done = new AtomicInteger();
        ConcurrentLinkedQueue<Runnable> retry = new ConcurrentLinkedQueue<>();
        int total = jobs.size();
        server.execute(() -> source.sendFeedback(() -> Text.literal("Checking " + total + " candidate spots on " + threads + " threads"), false));
        for (Runnable job : jobs) {
            pool.execute(() -> {
                try {
                    job.run();
                } catch (RuntimeException e) {
                    retry.add(job); // templates fill a cache on first use that isn't thread safe: try again alone below
                }
                int now = done.incrementAndGet();
                if (now * 10L / total != (now - 1) * 10L / total) { // every 10%
                    server.execute(() -> source.sendFeedback(() -> Text.literal("Structure map: " + (now * 100L / total) + "%")
                            .formatted(Formatting.GRAY), false));
                }
            });
        }
        pool.shutdown();
        pool.awaitTermination(1, TimeUnit.DAYS);
        for (Runnable job : retry) {
            try {
                job.run();
            } catch (RuntimeException e) {
                if (failures.getAndIncrement() == 0) {
                    Structuresexpanded.LOGGER.error("Structure map: a candidate spot failed", e);
                }
            }
        }

        Path file = write(server, world, filter, radius, new ArrayList<>(found));
        long took = System.currentTimeMillis() - started, seconds = took / 1000;
        server.execute(() -> DebugCommand.report(source, "Structure map", took));
        int count = found.size(), failed = failures.get();
        server.execute(() -> {
            source.sendFeedback(() -> Text.literal("Structure map done: " + count + " structures in " + seconds + "s"
                    + (failed > 0 ? " (" + failed + " spots failed, see log)" : "") + ". ")
                    .append(Text.literal(file.toString()).formatted(Formatting.UNDERLINE)
                            .styled(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(file.toString()))
                                    .withHoverEvent(new HoverEvent.ShowText(Text.literal("Click to copy"))))), false);
            if (!server.isDedicated()) {
                Util.getOperatingSystem().open(file); // singleplayer: the map is on this computer
            }
        });
    }

    // Which of the set's structures generates at this candidate chunk, if any (same steps as ChunkGenerator.setStructureStarts).
    @Nullable
    public static Found locate(ServerWorld world, StructurePlacementCalculator calculator, StructureSet set, ChunkPos chunk) {
        if (!set.placement().shouldGenerate(calculator, chunk.x, chunk.z)) {
            return null; // exclusion zone or frequency
        }
        List<StructureSet.WeightedEntry> entries = new ArrayList<>(set.structures());
        if (entries.size() == 1) {
            return tryStart(world, calculator, entries.getFirst(), chunk);
        }
        ChunkRandom random = new ChunkRandom(new CheckedRandom(0L));
        random.setCarverSeed(calculator.getStructureSeed(), chunk.x, chunk.z);
        int totalWeight = entries.stream().mapToInt(StructureSet.WeightedEntry::weight).sum();
        while (!entries.isEmpty()) {
            int pick = random.nextInt(totalWeight), index = 0;
            for (StructureSet.WeightedEntry entry : entries) {
                pick -= entry.weight();
                if (pick < 0) {
                    break;
                }
                index++;
            }
            StructureSet.WeightedEntry entry = entries.get(index);
            Found result = tryStart(world, calculator, entry, chunk);
            if (result != null) {
                return result;
            }
            entries.remove(index);
            totalWeight -= entry.weight();
        }
        return null;
    }

    @Nullable
    private static Found tryStart(ServerWorld world, StructurePlacementCalculator calculator, StructureSet.WeightedEntry entry, ChunkPos chunk) {
        Structure structure = entry.structure().value();
        ChunkGenerator generator = world.getChunkManager().getChunkGenerator();
        Predicate<RegistryEntry<net.minecraft.world.biome.Biome>> biomes = structure.getValidBiomes()::contains;
        StructureStart start = structure.createStructureStart(entry.structure(), world.getRegistryKey(), world.getRegistryManager(),
                generator, generator.getBiomeSource(), calculator.getNoiseConfig(), world.getServer().getStructureTemplateManager(),
                calculator.getStructureSeed(), chunk, 0, world, biomes);
        if (!start.hasChildren()) {
            return null;
        }
        BlockPos centre = start.getBoundingBox().getCenter();
        return new Found(centre.getX(), centre.getZ(), path(entry.structure()));
    }

    // The page (resources/structuresexpanded/structure_map.html) with the results put in.
    private static Path write(MinecraftServer server, ServerWorld world, String filter, int radius, List<Found> found) throws IOException {
        Map<String, Integer> ids = new TreeMap<>();
        found.forEach(f -> ids.putIfAbsent(f.id(), 0));
        structures(world.getRegistryManager()).stream().filter(path -> matches(path, filter)).forEach(path -> ids.putIfAbsent(path, 0));
        int index = 0;
        for (Map.Entry<String, Integer> entry : ids.entrySet()) {
            entry.setValue(index++);
        }
        StringBuilder json = new StringBuilder("{\"seed\":\"").append(world.getSeed()).append("\",\"radius\":").append(radius)
                .append(",\"filter\":\"").append(filter.replace("\"", "")).append("\",\"ids\":[");
        json.append(String.join(",", ids.keySet().stream().map(id -> "\"" + id + "\"").toList())).append("],\"points\":[");
        for (int i = 0; i < found.size(); i++) {
            Found f = found.get(i);
            json.append(i == 0 ? "" : ",").append(f.x()).append(',').append(f.z()).append(',').append(ids.get(f.id()));
        }
        json.append("]}");
        String page;
        try (InputStream in = StructureMap.class.getResourceAsStream("/structuresexpanded/structure_map.html")) {
            if (in == null) {
                throw new IOException("structure_map.html is missing from the mod");
            }
            page = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("/*DATA*/null", json);
        }
        Path file = server.getRunDirectory().resolve("structuresexpanded/maps/map_" + world.getSeed() + "_" + filter.replaceAll("[^a-z0-9_]", "-") + "_" + (2 * radius) + ".html");
        Files.createDirectories(file.getParent());
        Files.writeString(file, page, StandardCharsets.UTF_8);
        return file.toAbsolutePath();
    }

    // Ours and vanilla's, by map name.
    private static List<String> structures(DynamicRegistryManager registries) {
        return registries.getOrThrow(RegistryKeys.STRUCTURE).getKeys().stream().map(key -> name(key.getValue()))
                .filter(Objects::nonNull).sorted().toList();
    }

    // Ours by path ("well/well_savannah"), vanilla's as "vanilla/village_plains", other mods' null (left out).
    @Nullable
    private static String name(Identifier id) {
        return id.getNamespace().equals(Structuresexpanded.MOD_ID) ? id.getPath()
                : id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) ? VANILLA + "/" + id.getPath() : null;
    }

    @Nullable
    private static String path(RegistryEntry<Structure> structure) {
        return structure.getKey().map(key -> name(key.getValue())).orElse(null);
    }

    // "well/well_savannah" -> "well"; top-level ones ("copper_temple") are their own group.
    private static String group(String path) {
        int slash = path.indexOf('/');
        return slash < 0 ? path : path.substring(0, slash);
    }

    private static boolean matches(String path, String filter) {
        return filter.equals(ALL) || filter.equals(MOD) && !group(path).equals(VANILLA) || path.equals(filter) || group(path).equals(filter);
    }
}
