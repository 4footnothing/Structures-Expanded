package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerChunkManager;
import net.minecraft.structure.StructureSet;
import net.minecraft.structure.StructureStart;
import fourfootnothing.structuresexpanded.structure.CreekClearance;
import fourfootnothing.structuresexpanded.structure.SameTypeSpacing;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// Wheat fields: a big round patch of fully grown wheat on wet farmland (a water hole every 9 blocks, like a farm, and bunches of hay bales) round every spot the
// Farmer's Home set picks in the plains where the home really generates (its start is laid out here as vanilla would, once per spot:
// the spot's chunk is usually out of the region's reach). So the fields' rarity is that set's, and every field has its home.
// Runs in every plains chunk and plants the columns of the fields that reach into it.
public class WheatFieldFeature extends Feature<DefaultFeatureConfig> {

    private static final RegistryKey<StructureSet> FARMERS_HOMES = RegistryKey.of(RegistryKeys.STRUCTURE_SET, Structuresexpanded.id("farmers_home"));
    private static final int MIN_RADIUS = 41, MAX_RADIUS = 60;
    private static final double EDGE = 9, EDGE_SCALE = 0.05; // how far the rim wanders in and out
    private static final int REACH = 5;                      // chunks a field can reach from its middle (MAX_RADIUS + EDGE)
    private static final int WATER_GRID = 9;                 // water wets farmland 4 blocks round it
    private static final int BALE_GRID = 14;                 // one bunch of hay bales at most per cell this wide
    private static final int SURFACE_Y = 80;                // where the middle's biome is read: over the ground, under the peaks
    private static final Map<Key, Boolean> HOMES = new ConcurrentHashMap<>(); // per seed and spot: does a home generate there

    private record Key(long seed, long chunk) {
    }

    public WheatFieldFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ServerChunkManager manager = world.toServerWorld().getChunkManager();
        StructurePlacementCalculator calculator = manager.getStructurePlacementCalculator();
        if (!world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_PLANTS)
                || !(world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE_SET).getOptionalValue(FARMERS_HOMES).map(StructureSet::placement).orElse(null) instanceof RandomSpreadStructurePlacement placement)) {
            return false;
        }
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        Set<ChunkPos> middles = new HashSet<>();
        for (int x = -REACH; x <= REACH; x += REACH) {
            for (int z = -REACH; z <= REACH; z += REACH) {
                middles.add(placement.getStartChunk(calculator.getStructureSeed(), chunk.x + x, chunk.z + z));
            }
        }
        boolean planted = false;
        for (ChunkPos middle : middles) {
            int midX = middle.getStartX(), midZ = middle.getStartZ(); // the home's corner there (which way it lies from it is its rotation)
            if (Math.abs(middle.x - chunk.x) > REACH || Math.abs(middle.z - chunk.z) > REACH || !placement.shouldGenerate(calculator, middle.x, middle.z)
                    || !isPlains(manager.getChunkGenerator().getBiomeSource().getBiome(BiomeCoords.fromBlock(midX), BiomeCoords.fromBlock(SURFACE_Y), BiomeCoords.fromBlock(midZ),
                    manager.getNoiseConfig().getMultiNoiseSampler())) || !hasHome(world, middle)) {
                continue;
            }
            int radius = MIN_RADIUS + Random.create(middle.toLong()).nextInt(MAX_RADIUS - MIN_RADIUS + 1);
            for (int x = chunk.getStartX(); x <= chunk.getEndX(); x++) {
                for (int z = chunk.getStartZ(); z <= chunk.getEndZ(); z++) {
                    if (Math.hypot(x - midX, z - midZ) + Biome.FOLIAGE_NOISE.sample(x * EDGE_SCALE, z * EDGE_SCALE, false) * EDGE <= radius) {
                        planted |= plant(world, world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)));
                    }
                }
            }
        }
        return planted;
    }

    // The Farmer's Home set's start at this spot as ChunkGenerator.setStructureStarts makes it (after SameTypeSpacing's and CreekClearance's skips).
    private static boolean hasHome(StructureWorldAccess world, ChunkPos middle) {
        ServerChunkManager manager = world.toServerWorld().getChunkManager();
        long seed = manager.getStructurePlacementCalculator().getStructureSeed();
        return HOMES.computeIfAbsent(new Key(seed, middle.toLong()), key -> {
            RegistryEntry<StructureSet> set = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE_SET).getOrThrow(FARMERS_HOMES);
            RegistryEntry<Structure> home = set.value().structures().getFirst().structure();
            if (SameTypeSpacing.tooClose(manager.getChunkGenerator(), set.value(), home, manager.getStructurePlacementCalculator(), manager.getNoiseConfig(), world, middle)) {
                return false;
            }
            StructureStart start = home.value().createStructureStart(home, world.toServerWorld().getRegistryKey(), world.getRegistryManager(), manager.getChunkGenerator(),
                    manager.getChunkGenerator().getBiomeSource(), manager.getNoiseConfig(), world.toServerWorld().getStructureTemplateManager(), seed, middle, 0, world,
                    home.value().getValidBiomes()::contains);
            return start.hasChildren() && !CreekClearance.onCreek(start, manager.getNoiseConfig()); // as ChunkGeneratorMixin skips it
        });
    }

    private static boolean isPlains(RegistryEntry<Biome> biome) {
        return biome.matchesKey(BiomeKeys.PLAINS) || biome.matchesKey(BiomeKeys.SUNFLOWER_PLAINS);
    }

    // One column: grass (through whatever plant grew on it) becomes wet farmland with ripe wheat, or one of the field's water holes.
    private static boolean plant(StructureWorldAccess world, BlockPos pos) {
        BlockPos ground = pos.down();
        BlockState on = world.getBlockState(pos);
        if (!world.getBlockState(ground).isOf(Blocks.GRASS_BLOCK) || !(on.isAir() || on.isReplaceable() && on.getFluidState().isEmpty())
                || !isPlains(world.getBiome(pos)) || StructureClearance.blocksFeature(world, pos, 0, 0, 0)) {
            return false;
        }
        if (world.getBlockState(pos.up()).isReplaceable()) {
            world.setBlockState(pos.up(), Blocks.AIR.getDefaultState(), 2); // top half of tall grass
        }
        int bales = bales(pos.getX(), pos.getZ());
        if (bales > 0) {
            world.setBlockState(pos, Blocks.HAY_BLOCK.getDefaultState(), 2);
            if (bales > 1) {
                world.setBlockState(pos.up(), Blocks.HAY_BLOCK.getDefaultState(), 2);
            }
            return true;
        }
        if (Math.floorMod(pos.getX(), WATER_GRID) == 4 && Math.floorMod(pos.getZ(), WATER_GRID) == 4 && holdsWater(world, ground)) {
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
            world.setBlockState(ground, Blocks.WATER.getDefaultState(), 2);
            return true;
        }
        world.setBlockState(ground, Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE), 2);
        world.setBlockState(pos, Blocks.WHEAT.getDefaultState().with(CropBlock.AGE, CropBlock.MAX_AGE), 2);
        return true;
    }

    // Hay bales to stack on this column (0: none). About a third of the 14-block grid cells hold a bunch: usually 2x2, a quarter of them
    // 3x2, and a third have one bale more on top of a corner.
    private static int bales(int x, int z) {
        int cellX = Math.floorDiv(x, BALE_GRID), cellZ = Math.floorDiv(z, BALE_GRID);
        Random random = Random.create(MathHelper.hashCode(cellX, 7, cellZ));
        if (random.nextInt(3) != 0) {
            return 0;
        }
        int dx = x - cellX * BALE_GRID - random.nextInt(BALE_GRID - 2), dz = z - cellZ * BALE_GRID - random.nextInt(BALE_GRID - 2);
        boolean wide = random.nextInt(4) == 0, stacked = random.nextInt(3) == 0;
        if (dx < 0 || dz < 0 || dx > (wide ? 2 : 1) || dz > 1) {
            return 0;
        }
        return stacked && dx == random.nextInt(2) && dz == random.nextInt(2) ? 2 : 1;
    }

    // Soil on all four sides and something under it: water here stays put.
    private static boolean holdsWater(StructureWorldAccess world, BlockPos ground) {
        for (Direction side : Direction.Type.HORIZONTAL) {
            BlockState state = world.getBlockState(ground.offset(side));
            if (!state.isIn(BlockTags.DIRT) && !state.isOf(Blocks.FARMLAND)) {
                return false;
            }
        }
        return world.getBlockState(ground.down()).isOpaqueFullCube();
    }
}
