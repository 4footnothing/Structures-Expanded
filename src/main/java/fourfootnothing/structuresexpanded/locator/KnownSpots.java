package fourfootnothing.structuresexpanded.locator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.map.StructureMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureSet;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

// What each spot of our structure sets holds, per world, saved with it: filled as chunks generate (what really started there) and by
// StructureMap.locate where a replay's answer is certain. Locator books and the structure map read it before replaying placement, so they
// answer at once in pre-generated (e.g. Chunky) or already mapped land. Replayed answers count only for the mod version that worked them
// out (a later one may place differently); generated ones always.
// shortcut: chunks generated before this was added aren't known (books replay them as before); reading their saved starts would fill them in.
public final class KnownSpots extends PersistentState {

    private static final String VERSION = FabricLoader.getInstance().getModContainer(Structuresexpanded.MOD_ID)
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("?");
    private static final Map<RegistryKey<World>, KnownSpots> BY_WORLD = new ConcurrentHashMap<>();
    private static final Spot NONE = new Spot("", 0, 0, false), NONE_GENERATED = new Spot("", 0, 0, true);

    // id "": none of the set starts there
    private record Spot(String id, int x, int z, boolean generated) {
    }

    private record Found(long chunk, String id, int x, int z, boolean generated) {
        static final Codec<Found> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.LONG.fieldOf("chunk").forGetter(Found::chunk),
                Codec.STRING.fieldOf("id").forGetter(Found::id), Codec.INT.fieldOf("x").forGetter(Found::x), Codec.INT.fieldOf("z").forGetter(Found::z),
                Codec.BOOL.fieldOf("generated").forGetter(Found::generated)).apply(i, Found::new));
    }

    // One set as saved: empty spots as chunk lists (most of them), the others one by one.
    private record Saved(long[] empty, long[] emptyGenerated, List<Found> found) {
        static final Codec<long[]> LONGS = Codec.LONG_STREAM.xmap(stream -> stream.toArray(), Arrays::stream);
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(LONGS.fieldOf("empty").forGetter(Saved::empty),
                LONGS.fieldOf("empty_generated").forGetter(Saved::emptyGenerated), Found.CODEC.listOf().fieldOf("found").forGetter(Saved::found))
                .apply(i, Saved::new));
    }

    private static final Codec<KnownSpots> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("version").forGetter(spots -> VERSION),
            Codec.unboundedMap(Codec.STRING, Saved.CODEC).fieldOf("sets").forGetter(KnownSpots::save)).apply(i, KnownSpots::new));
    private static final PersistentStateType<KnownSpots> TYPE = new PersistentStateType<>("structuresexpanded_known_spots", KnownSpots::new, CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final Map<String, Map<Long, Spot>> sets = new ConcurrentHashMap<>(); // set id -> chunk -> spot

    private KnownSpots() {
    }

    private KnownSpots(String version, Map<String, Saved> saved) {
        boolean current = version.equals(VERSION);
        saved.forEach((set, data) -> {
            Map<Long, Spot> spots = spots(set);
            for (long chunk : data.emptyGenerated()) {
                spots.put(chunk, NONE_GENERATED);
            }
            for (Found found : data.found()) {
                if (current || found.generated()) {
                    spots.put(found.chunk(), new Spot(found.id(), found.x(), found.z(), found.generated()));
                }
            }
            if (current) {
                for (long chunk : data.empty()) {
                    spots.putIfAbsent(chunk, NONE);
                }
            }
        });
    }

    public static void register() {
        ServerWorldEvents.LOAD.register((server, world) -> BY_WORLD.put(world.getRegistryKey(), world.getPersistentStateManager().getOrCreate(TYPE)));
        ServerWorldEvents.UNLOAD.register((server, world) -> BY_WORLD.remove(world.getRegistryKey()));
    }

    private Map<Long, Spot> spots(String set) {
        return sets.computeIfAbsent(set, key -> new ConcurrentHashMap<>());
    }

    private Map<String, Saved> save() {
        Map<String, Saved> saved = new HashMap<>();
        sets.forEach((set, spots) -> {
            List<Long> empty = new ArrayList<>(), emptyGenerated = new ArrayList<>();
            List<Found> found = new ArrayList<>();
            spots.forEach((chunk, spot) -> {
                if (!spot.id().isEmpty()) {
                    found.add(new Found(chunk, spot.id(), spot.x(), spot.z(), spot.generated()));
                } else {
                    (spot.generated() ? emptyGenerated : empty).add(chunk);
                }
            });
            saved.put(set, new Saved(empty.stream().mapToLong(Long::longValue).toArray(), emptyGenerated.stream().mapToLong(Long::longValue).toArray(), found));
        });
        return saved;
    }

    // The spot's structure (empty: none of the set's starts there), or null when it isn't known.
    @SuppressWarnings("OptionalAssignedToNull")
    @Nullable
    public static Optional<StructureMap.Found> get(ServerWorld world, Identifier set, ChunkPos chunk) {
        KnownSpots known = BY_WORLD.get(world.getRegistryKey());
        Spot spot = known == null ? null : known.sets.getOrDefault(set.toString(), Map.of()).get(chunk.toLong());
        return spot == null ? null : spot.id().isEmpty() ? Optional.empty() : Optional.of(new StructureMap.Found(spot.x(), spot.z(), spot.id()));
    }

    // A replay's certain answer (found null: none of the set starts there).
    public static void replayed(ServerWorld world, Identifier set, ChunkPos chunk, @Nullable StructureMap.Found found) {
        KnownSpots known = BY_WORLD.get(world.getRegistryKey());
        if (known != null && known.spots(set.toString()).putIfAbsent(chunk.toLong(), found == null ? NONE : new Spot(found.id(), found.x(), found.z(), false)) == null) {
            known.markDirty();
        }
    }

    // A chunk's structure starts are set (ChunkGeneratorMixin): what each of our sets' spots in it really got.
    public static void generated(RegistryKey<World> world, StructurePlacementCalculator calculator, Chunk chunk) {
        KnownSpots known = BY_WORLD.get(world);
        if (known == null) {
            return;
        }
        ChunkPos pos = chunk.getPos();
        for (RegistryEntry<StructureSet> set : calculator.getStructureSets()) {
            if (set.getKey().isEmpty() || set.value().structures().stream().noneMatch(entry -> StructureMap.ours(entry.structure()))
                    || !set.value().placement().shouldGenerate(calculator, pos.x, pos.z)) {
                continue;
            }
            Spot spot = NONE_GENERATED;
            for (StructureSet.WeightedEntry entry : set.value().structures()) {
                StructureStart start = chunk.getStructureStart(entry.structure().value());
                String path = StructureMap.path(entry.structure());
                if (start != null && start.hasChildren() && path != null) {
                    BlockPos centre = start.getBoundingBox().getCenter();
                    spot = new Spot(path, centre.getX(), centre.getZ(), true);
                    break;
                }
            }
            known.spots(set.getKey().get().getValue().toString()).put(pos.toLong(), spot);
            known.markDirty();
        }
    }
}
