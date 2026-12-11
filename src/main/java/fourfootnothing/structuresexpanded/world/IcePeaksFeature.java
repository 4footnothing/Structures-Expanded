package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerChunkManager;
import net.minecraft.structure.StructureSet;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.chunk.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

// Jagged ice peaks round the ice spire: sharp packed-ice spikes like the icebergs of frozen oceans (blue ice streaks, snow on top),
// each a tall point with a crown of smaller ones, scattered 42-140 blocks from the spire's middle. The spire's real start is laid out
// once per ring spot (as WheatFieldFeature does the Farmer's Home's), so the peaks ring it where it really stands. Runs once per chunk in
// the snowy biomes round it and builds the peaks' columns that fall in that chunk.
public class IcePeaksFeature extends Feature<DefaultFeatureConfig> {

    private static final RegistryKey<StructureSet> SPIRES = RegistryKey.of(RegistryKeys.STRUCTURE_SET, Structuresexpanded.id("ice_spire"));
    private static final int INNER = 42, OUTER = 140, PEAKS = 18, SINK = 2;
    private static final int SHIFT = 25 + 96; // the spire's middle lies up to half its template + its search_radius off the ring spot
    private static final int REACH = (OUTER + 16 + SHIFT) / 16 + 1; // chunks from a spire's spot to the furthest peak column
    private static final Map<Long, List<Peak>> SPOTS = new ConcurrentHashMap<>(); // per structure seed and ring spot: its peaks (none: no spire)

    // One spike: its middle, base radius and height; its outline wobbles with lobes, so the sides look chipped.
    private record Peak(double x, double z, double radius, double height, int lobes, double phase1, double phase2) {

        int height(int bx, int bz) {
            double dx = bx + 0.5 - x, dz = bz + 0.5 - z, angle = Math.atan2(dz, dx);
            double edge = radius * (0.72 + 0.18 * Math.sin(lobes * angle + phase1) + 0.1 * Math.sin((lobes + 3) * angle + phase2));
            double t = 1 - Math.sqrt(dx * dx + dz * dz) / edge;
            return t <= 0 ? 0 : (int) (height * Math.pow(t, 1.3)) - (t < 0.7 && (MathHelper.hashCode(bx, 0, bz) & 1) == 0 ? 1 : 0); // stepped facets
        }
    }

    public IcePeaksFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ServerChunkManager manager = world.toServerWorld().getChunkManager();
        Optional<RegistryEntry.Reference<StructureSet>> set = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE_SET).getOptional(SPIRES);
        if (set.isEmpty() || !(set.get().value().placement() instanceof ConcentricRingsStructurePlacement rings)) {
            return false;
        }
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        List<Peak> near = new ArrayList<>();
        for (ChunkPos spot : manager.getStructurePlacementCalculator().getPlacementPositions(rings)) {
            if (Math.abs(spot.x - chunk.x) <= REACH && Math.abs(spot.z - chunk.z) <= REACH) {
                near.addAll(peaks(world, set.get(), spot));
            }
        }
        if (near.isEmpty()) {
            return false;
        }
        boolean built = false;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
            for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                int height = 0;
                for (Peak peak : near) {
                    height = Math.max(height, peak.height(x, z));
                }
                int ground = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z);
                if (height <= 0 || ground != world.getTopY(Heightmap.Type.WORLD_SURFACE_WG, x, z) // water over the ground
                        || StructureClearance.blocksFeature(world, pos.set(x, ground, z), 0, height, 2)) {
                    continue;
                }
                for (int y = ground - SINK; y < ground + height; y++) {
                    world.setBlockState(pos.set(x, y, z), block(x, y, z, y == ground + height - 1 && height > 2), 2);
                }
                built = true;
            }
        }
        return built;
    }

    // Packed ice with diagonal streaks of blue ice, a snow block on top of most columns.
    private static BlockState block(int x, int y, int z, boolean top) {
        if (top && (MathHelper.hashCode(x, y, z) & 3) != 0) {
            return Blocks.SNOW_BLOCK.getDefaultState();
        }
        return Math.floorMod(x + z + 2 * y, 11) < 2 ? Blocks.BLUE_ICE.getDefaultState() : Blocks.PACKED_ICE.getDefaultState();
    }

    // The peaks round the spire at this ring spot (none if no spire generates there): its real start, laid out once.
    private static List<Peak> peaks(StructureWorldAccess world, RegistryEntry<StructureSet> set, ChunkPos spot) {
        ServerChunkManager manager = world.toServerWorld().getChunkManager();
        long seed = manager.getStructurePlacementCalculator().getStructureSeed();
        return SPOTS.computeIfAbsent(seed * 31 + spot.toLong(), key -> {
            RegistryEntry<Structure> spire = set.value().structures().getFirst().structure();
            StructureStart start = spire.value().createStructureStart(spire, world.toServerWorld().getRegistryKey(), world.getRegistryManager(), manager.getChunkGenerator(),
                    manager.getChunkGenerator().getBiomeSource(), manager.getNoiseConfig(), world.toServerWorld().getStructureTemplateManager(), seed, spot, 0, world,
                    spire.value().getValidBiomes()::contains);
            if (!start.hasChildren()) {
                return List.of();
            }
            BlockBox box = BlockBox.encompass(start.getChildren().stream().map(piece -> piece.getBoundingBox()).toList()).orElseThrow();
            BlockPos middle = box.getCenter();
            Random random = Random.create(seed ^ spot.toLong() * 0x9E3779B97F4A7C15L);
            List<Peak> peaks = new ArrayList<>();
            for (int i = 0; i < PEAKS; i++) {
                double angle = random.nextDouble() * Math.PI * 2, distance = INNER + random.nextDouble() * (OUTER - INNER);
                double x = middle.getX() + Math.cos(angle) * distance, z = middle.getZ() + Math.sin(angle) * distance;
                double radius = 4 + random.nextInt(6), height = radius * (2.2 + random.nextDouble() * 1.6);
                peaks.add(peak(random, x, z, radius, height));
                for (int crown = 2 + random.nextInt(2); crown > 0; crown--) { // smaller spikes round it: a jagged crown
                    double around = random.nextDouble() * Math.PI * 2, out = radius * (0.5 + random.nextDouble() * 0.3);
                    peaks.add(peak(random, x + Math.cos(around) * out, z + Math.sin(around) * out, radius * 0.5, height * (0.55 + random.nextDouble() * 0.25)));
                }
            }
            return peaks;
        });
    }

    private static Peak peak(Random random, double x, double z, double radius, double height) {
        return new Peak(x, z, radius, height, 5 + random.nextInt(3), random.nextDouble() * Math.PI * 2, random.nextDouble() * Math.PI * 2);
    }
}
