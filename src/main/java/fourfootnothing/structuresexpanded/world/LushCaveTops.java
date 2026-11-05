package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.command.DebugCommand;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import com.mojang.datafixers.util.Pair;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.text.Texts;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

// /locate biome structuresexpanded:lush_tops: nearest swamp, mangrove swamp or jungle with lush caves below, where LushBushFeature grows its bushes,
// or Nature's Followers house (their lush surroundings), whichever is closer. Not a real biome, just an extra word under vanilla's /locate biome (a literal wins over the biome argument).
// Same search shape as vanilla: square rings around the player every 32 blocks, the closest hit of the first ring that has one.
// Runs on its own thread (a search that finds nothing checks ~66k columns), the answer comes back in chat in vanilla's own words.
public class LushCaveTops {

    private static final String NAME = "structuresexpanded:lush_tops", SHORT_NAME = "lush_tops";
    private static final List<RegistryKey<Structure>> HOUSES = Stream.of("natures_followers/natures_followers_glow_berry", "natures_followers/natures_followers_apple")
            .map(path -> RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id(path))).toList();
    private static final AtomicBoolean RUNNING = new AtomicBoolean();
    private static final int RADIUS = 4096;
    private static final int STEP = 32;
    private static final int[] QUICK_DEPTHS = {48, 32, 16, 0, -16, -32, -48}; // cheap first look for lush caves in a column
    private static final int CAVE_SEARCH_STEP = 8;                            // then the bushes' own check below the surface

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal("locate").requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("biome")
                                .then(CommandManager.literal(NAME).executes(context -> locate(context.getSource())))
                                .then(CommandManager.literal(SHORT_NAME).executes(context -> locate(context.getSource())))))); // like plains for minecraft:plains
    }

    private static int locate(ServerCommandSource source) {
        if (!RUNNING.compareAndSet(false, true)) {
            source.sendError(Text.literal("Already searching for a " + NAME));
            return 0;
        }
        ServerWorld world = source.getWorld();
        BlockPos origin = BlockPos.ofFloored(source.getPosition());
        long houseStarted = System.currentTimeMillis();
        BlockPos house = nearestHouse(world, origin); // structure lookups stay on the server thread, like vanilla's /locate structure
        long houseTook = System.currentTimeMillis() - houseStarted;
        Thread thread = new Thread(() -> {
            try {
                long started = System.currentTimeMillis() - houseTook;
                BlockPos found = closer(origin, search(world, origin), house);
                long took = System.currentTimeMillis() - started;
                world.getServer().execute(() -> report(source, origin, found, took));
            } catch (RuntimeException e) {
                Structuresexpanded.LOGGER.error("lush_tops search failed", e);
                world.getServer().execute(() -> source.sendError(Text.literal("Search failed: " + e)));
            } finally {
                RUNNING.set(false);
            }
        }, "Lush tops search");
        thread.setDaemon(true);
        thread.start();
        DebugCommand.reportsLater();
        return 1;
    }

    @Nullable
    private static BlockPos search(ServerWorld world, BlockPos origin) {
        ChunkGenerator generator = world.getChunkManager().getChunkGenerator();
        NoiseConfig noise = world.getChunkManager().getNoiseConfig();
        for (int ring = 0; ring <= RADIUS / STEP; ring++) {
            BlockPos best = null;
            int bestDistance = Integer.MAX_VALUE; // in steps, squared
            for (int i = -ring; i <= ring; i++) {
                for (int j = -ring; j <= ring; j++) {
                    if (Math.max(Math.abs(i), Math.abs(j)) != ring) {
                        continue; // only the ring's edge
                    }
                    BlockPos hit = check(world, generator, noise, origin.getX() + i * STEP, origin.getZ() + j * STEP);
                    if (hit != null && i * i + j * j < bestDistance) {
                        best = hit;
                        bestDistance = i * i + j * j;
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos nearestHouse(ServerWorld world, BlockPos origin) {
        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        ChunkGenerator generator = world.getChunkManager().getChunkGenerator();
        Pair<BlockPos, RegistryEntry<Structure>> found = generator.locateStructure(world, RegistryEntryList.of(HOUSES.stream().map(structures::getOrThrow).toList()),
                origin, RADIUS / 16, false);
        if (found == null) {
            return null;
        }
        BlockPos pos = found.getFirst();
        return new BlockPos(pos.getX(), generator.getHeightInGround(pos.getX(), pos.getZ(), Heightmap.Type.WORLD_SURFACE_WG, world, world.getChunkManager().getNoiseConfig()), pos.getZ());
    }

    @Nullable
    private static BlockPos closer(BlockPos origin, @Nullable BlockPos a, @Nullable BlockPos b) {
        if (a == null || b == null) {
            return a == null ? b : a;
        }
        return horizontal(origin, a) <= horizontal(origin, b) ? a : b;
    }

    private static long horizontal(BlockPos origin, BlockPos pos) {
        long dx = pos.getX() - origin.getX(), dz = pos.getZ() - origin.getZ();
        return dx * dx + dz * dz;
    }

    private static void report(ServerCommandSource source, BlockPos origin, @Nullable BlockPos found, long took) {
        if (found == null) {
            source.sendError(Text.translatable("commands.locate.biome.not_found", NAME));
            return;
        }
        int distance = MathHelper.floor(MathHelper.sqrt((float) origin.getSquaredDistance(found)));
        Text coords = Texts.bracketed(Text.translatable("chat.coordinates", found.getX(), found.getY(), found.getZ())).styled(style -> style
                .withColor(Formatting.GREEN)
                .withClickEvent(new ClickEvent.SuggestCommand("/tp @s " + found.getX() + " " + found.getY() + " " + found.getZ()))
                .withHoverEvent(new HoverEvent.ShowText(Text.translatable("chat.coordinates.tooltip"))));
        source.sendFeedback(() -> Text.translatable("commands.locate.biome.success", NAME, coords, distance), false);
        DebugCommand.report(source, "/locate biome " + NAME, took);
    }

    // The column's ground if it's a lush bush biome with lush caves somewhere under it, else null.
    private static BlockPos check(ServerWorld world, ChunkGenerator generator, NoiseConfig noise, int x, int z) {
        BiomeSource biomes = generator.getBiomeSource();
        MultiNoiseUtil.MultiNoiseSampler sampler = noise.getMultiNoiseSampler();
        boolean lush = false;
        for (int y : QUICK_DEPTHS) {
            lush |= isLush(biomes.getBiome(BiomeCoords.fromBlock(x), BiomeCoords.fromBlock(y), BiomeCoords.fromBlock(z), sampler));
        }
        if (!lush) {
            return null;
        }
        int ground = generator.getHeightInGround(x, z, Heightmap.Type.WORLD_SURFACE_WG, world, noise);
        RegistryEntry<Biome> surface = biomes.getBiome(BiomeCoords.fromBlock(x), BiomeCoords.fromBlock(ground + 1), BiomeCoords.fromBlock(z), sampler);
        if (ModFeatures.LUSH_BUSH_BIOMES.stream().noneMatch(surface::matchesKey)) {
            return null;
        }
        for (int y = ground - CAVE_SEARCH_STEP; y > world.getBottomY(); y -= CAVE_SEARCH_STEP) {
            if (isLush(biomes.getBiome(BiomeCoords.fromBlock(x), BiomeCoords.fromBlock(y), BiomeCoords.fromBlock(z), sampler))) {
                return new BlockPos(x, ground, z);
            }
        }
        return null;
    }

    private static boolean isLush(RegistryEntry<Biome> biome) {
        return biome.matchesKey(BiomeKeys.LUSH_CAVES);
    }
}
