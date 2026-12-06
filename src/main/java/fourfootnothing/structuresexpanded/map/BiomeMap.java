package fourfootnothing.structuresexpanded.map;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.command.DebugCommand;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

// /structuresexpanded map biome [size]: the biomes of this world (size x size blocks around 0 0, default 20k), ours included, as an
// interactive HTML map with three layers to switch between: the surface, underground (y 16: lush, dripstone, webbed and desert caves)
// and deep (y -48: the deep dark). Asks the world's biome source itself, one sample per pixel of at most 1600 x 1600.
public class BiomeMap {

    private static final int SIZE = 20_000, MIN_SIZE = 1_000, MAX_SIZE = 100_000, MAX_PIXELS = 1600;
    private static final String[] LAYERS = {"Surface", "Underground", "Deep"};
    private static final int UNDERGROUND = 16, DEEP = -48; // block y of the two cave layers (the surface one samples the top of the world)
    private static final AtomicBoolean RUNNING = new AtomicBoolean();

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal(Structuresexpanded.MOD_ID)
                        .then(CommandManager.literal("map").requires(source -> source.hasPermissionLevel(2))
                                .then(CommandManager.literal("biome").executes(context -> start(context, SIZE))
                                        .then(CommandManager.argument("size", IntegerArgumentType.integer(MIN_SIZE, MAX_SIZE))
                                                .executes(context -> start(context, IntegerArgumentType.getInteger(context, "size"))))))));
    }

    private static int start(CommandContext<ServerCommandSource> context, int size) {
        ServerCommandSource source = context.getSource();
        if (!RUNNING.compareAndSet(false, true)) {
            source.sendError(Text.literal("A biome map is already being made"));
            return 0;
        }
        ServerWorld world = source.getWorld();
        int step = Math.max(4, (size + MAX_PIXELS - 1) / MAX_PIXELS + 3 & ~3); // blocks a pixel: whole biome cells
        source.sendFeedback(() -> Text.literal("Mapping biomes in " + size + " x " + size + " blocks, " + step + " blocks a pixel..."), false);
        Thread thread = new Thread(() -> {
            try {
                run(source, world, size / 2, step);
            } catch (Exception e) {
                Structuresexpanded.LOGGER.error("Biome map failed", e);
                world.getServer().execute(() -> source.sendError(Text.literal("Biome map failed: " + e)));
            } finally {
                RUNNING.set(false);
            }
        }, "Biome map");
        thread.setDaemon(true);
        thread.start();
        DebugCommand.reportsLater();
        return 1;
    }

    private static void run(ServerCommandSource source, ServerWorld world, int radius, int step) throws Exception {
        long started = System.currentTimeMillis();
        MinecraftServer server = world.getServer();
        BiomeSource biomes = world.getChunkManager().getChunkGenerator().getBiomeSource();
        MultiNoiseUtil.MultiNoiseSampler noise = world.getChunkManager().getNoiseConfig().getMultiNoiseSampler();
        int width = 2 * radius / step, top = BiomeCoords.fromBlock(world.getTopYInclusive());
        int[] heights = {top, BiomeCoords.fromBlock(Math.max(UNDERGROUND, world.getBottomY())), BiomeCoords.fromBlock(Math.max(DEEP, world.getBottomY()))};
        Map<RegistryEntry<Biome>, Integer> ids = new ConcurrentHashMap<>();
        List<RegistryEntry<Biome>> order = new ArrayList<>();
        short[][] layers = new short[LAYERS.length][width * width];
        int threads = Math.max(1, Runtime.getRuntime().availableProcessors() - 2);
        ExecutorService pool = Executors.newFixedThreadPool(threads, runnable -> {
            Thread thread = new Thread(runnable, "Biome map worker");
            thread.setDaemon(true);
            return thread;
        });
        AtomicInteger rows = new AtomicInteger();
        List<Future<?>> jobs = new ArrayList<>();
        for (int row = 0; row < width; row++) {
            int z = row;
            jobs.add(pool.submit(() -> {
                int quartZ = BiomeCoords.fromBlock(-radius + z * step + step / 2);
                for (int x = 0; x < width; x++) {
                    int quartX = BiomeCoords.fromBlock(-radius + x * step + step / 2);
                    for (int layer = 0; layer < LAYERS.length; layer++) {
                        RegistryEntry<Biome> biome = biomes.getBiome(quartX, heights[layer], quartZ, noise);
                        layers[layer][z * width + x] = (short) (int) ids.computeIfAbsent(biome, entry -> {
                            synchronized (order) {
                                order.add(entry);
                                return order.size() - 1;
                            }
                        });
                    }
                }
                int done = rows.incrementAndGet();
                if (done * 10L / width != (done - 1) * 10L / width) {
                    server.execute(() -> source.sendFeedback(() -> Text.literal("Biome map: " + (done * 100L / width) + "%").formatted(Formatting.GRAY), false));
                }
            }));
        }
        pool.shutdown();
        for (Future<?> job : jobs) {
            job.get(); // a failed row fails the map
        }
        Path file = write(server, world, radius, step, width, order, layers);
        long took = System.currentTimeMillis() - started;
        server.execute(() -> {
            DebugCommand.report(source, "Biome map", took);
            source.sendFeedback(() -> Text.literal("Biome map done: " + order.size() + " biomes in " + took / 1000 + "s. ")
                    .append(Text.literal(file.toString()).formatted(Formatting.UNDERLINE)
                            .styled(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(file.toString()))
                                    .withHoverEvent(new HoverEvent.ShowText(Text.literal("Click to copy"))))), false);
            if (!server.isDedicated()) {
                Util.getOperatingSystem().open(file); // singleplayer: the map is on this computer
            }
        });
    }

    // The page (resources/structuresexpanded/biome_map.html) with the results put in: each layer run-length coded (biome index, then the
    // run's length as a varint) in base64.
    private static Path write(MinecraftServer server, ServerWorld world, int radius, int step, int width, List<RegistryEntry<Biome>> order, short[][] layers) throws IOException {
        StringBuilder json = new StringBuilder("{\"seed\":\"").append(world.getSeed()).append("\",\"radius\":").append(radius).append(",\"step\":").append(step)
                .append(",\"width\":").append(width).append(",\"biomes\":[");
        for (int i = 0; i < order.size(); i++) {
            json.append(i == 0 ? "\"" : ",\"").append(order.get(i).getKey().map(key -> key.getValue().toString()).orElse("unknown")).append('"');
        }
        json.append("],\"layers\":[");
        for (int layer = 0; layer < layers.length; layer++) {
            json.append(layer == 0 ? "" : ",").append("{\"name\":\"").append(LAYERS[layer]).append("\",\"y\":")
                    .append(layer == 0 ? "\"surface\"" : String.valueOf(layer == 1 ? UNDERGROUND : DEEP))
                    .append(",\"data\":\"").append(Base64.getEncoder().encodeToString(runs(layers[layer]))).append("\"}");
        }
        json.append("]}");
        String page;
        try (InputStream in = BiomeMap.class.getResourceAsStream("/structuresexpanded/biome_map.html")) {
            if (in == null) {
                throw new IOException("biome_map.html is missing from the mod");
            }
            page = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("/*DATA*/null", json);
        }
        Path file = server.getRunDirectory().resolve("structuresexpanded/maps/biomes_" + world.getSeed() + "_" + (2 * radius) + ".html");
        Files.createDirectories(file.getParent());
        Files.writeString(file, page, StandardCharsets.UTF_8);
        return file.toAbsolutePath();
    }

    private static byte[] runs(short[] cells) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < cells.length; ) {
            int start = i;
            while (i < cells.length && cells[i] == cells[start]) {
                i++;
            }
            out.write(cells[start]); // fewer than 256 biomes
            for (int length = i - start; ; length >>>= 7) {
                out.write(length > 0x7F ? length & 0x7F | 0x80 : length);
                if (length <= 0x7F) {
                    break;
                }
            }
        }
        return out.toByteArray();
    }
}
