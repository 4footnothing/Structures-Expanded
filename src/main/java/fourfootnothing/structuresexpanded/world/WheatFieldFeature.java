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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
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
import java.util.Set;

// Wheat fields: a big round patch of fully grown wheat on wet farmland (a water hole every 9 blocks, like a farm) round every spot the
// Farmer's Home set picks in the plains, whether or not the home fits there. So how rare the fields are is that set's spacing and
// frequency, and a Farmer's Home always stands in one. Runs in every plains chunk and plants the columns of the fields that reach into it.
public class WheatFieldFeature extends Feature<DefaultFeatureConfig> {

    private static final RegistryKey<StructureSet> FARMERS_HOMES = RegistryKey.of(RegistryKeys.STRUCTURE_SET, Structuresexpanded.id("farmers_home"));
    private static final int MIN_RADIUS = 41, MAX_RADIUS = 60;
    private static final double EDGE = 9, EDGE_SCALE = 0.05; // how far the rim wanders in and out
    private static final int REACH = 5;                      // chunks a field can reach from its middle (MAX_RADIUS + EDGE)
    private static final int WATER_GRID = 9;                 // water wets farmland 4 blocks round it
    private static final int SURFACE_Y = 80;                 // where the middle's biome is read: over the ground, under the peaks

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
                    manager.getNoiseConfig().getMultiNoiseSampler()))) {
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
        if (Math.floorMod(pos.getX(), WATER_GRID) == 4 && Math.floorMod(pos.getZ(), WATER_GRID) == 4 && holdsWater(world, ground)) {
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
            world.setBlockState(ground, Blocks.WATER.getDefaultState(), 2);
            return true;
        }
        world.setBlockState(ground, Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE), 2);
        world.setBlockState(pos, Blocks.WHEAT.getDefaultState().with(CropBlock.AGE, CropBlock.MAX_AGE), 2);
        return true;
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
