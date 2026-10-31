package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// Frozen rivers freeze from the banks in: firm blue ice by the edges, then packed ice, then plain ice down the middle. How far each reaches
// swells and shrinks along the river (the same on both sides of a chunk line): some stretches have wide shelves, some none, so the banks
// aren't traced by an even stripe. Runs after vanilla's freezing, chunk by chunk.
public class FrozenRiverIceFeature extends Feature<DefaultFeatureConfig> {

    private static final double BLUE = 0.9, BLUE_SWELL = 3.2, PACKED = 3.5, PACKED_SWELL = 4.5; // blocks from the bank: on average, and how far that swings
    private static final double STRETCH = 0.045, RAGGED = 0.2, RAGGED_WIDTH = 1.2; // length of the swells; a small wobble on every border
    private static final int REACH = 8, SURFACE_LOOK = 3; // how far a bank can be seen; how far under the top the ice can be (snow on it)
    private static final List<int[]> NEAREST_FIRST = offsets();

    public FrozenRiverIceFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    private static List<int[]> offsets() {
        List<int[]> offsets = new ArrayList<>();
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                if ((x != 0 || z != 0) && x * x + z * z <= REACH * REACH) {
                    offsets.add(new int[]{x, z});
                }
            }
        }
        offsets.sort(Comparator.comparingInt(offset -> offset[0] * offset[0] + offset[1] * offset[1]));
        return offsets;
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        if (!world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_WORLDGEN)) {
            return false; // vanilla's ice
        }
        BlockPos origin = context.getOrigin();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        boolean changed = false;
        for (int x = origin.getX(); x < origin.getX() + 16; x++) {
            for (int z = origin.getZ(); z < origin.getZ() + 16; z++) {
                pos.set(x, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), z); // the ice under overhanging leaves too
                for (int down = 0; down < SURFACE_LOOK && !world.getBlockState(pos).isOf(Blocks.ICE); down++) {
                    pos.move(0, -1, 0);
                }
                if (world.getBlockState(pos).isOf(Blocks.ICE) && world.getBiome(pos).matchesKey(BiomeKeys.FROZEN_RIVER)) {
                    double distance = distanceToBank(world, pos) + Biome.FOLIAGE_NOISE.sample(x * RAGGED, z * RAGGED, false) * RAGGED_WIDTH;
                    double swell = Biome.FOLIAGE_NOISE.sample(x * STRETCH + 80, z * STRETCH + 80, false);
                    double blueSwell = Biome.FOLIAGE_NOISE.sample(x * STRETCH * 1.6 - 80, z * STRETCH * 1.6 - 80, false);
                    double packed = PACKED + swell * PACKED_SWELL, blue = Math.min(BLUE + (swell + blueSwell) / 2 * BLUE_SWELL, packed - 1);
                    if (distance < packed) {
                        world.setBlockState(pos, (distance < blue ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).getDefaultState(), 2);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    // Straight-line blocks to the nearest bank at the ice's own height, or a long way if there's none in reach.
    private static double distanceToBank(StructureWorldAccess world, BlockPos ice) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int[] offset : NEAREST_FIRST) {
            pos.set(ice.getX() + offset[0], ice.getY(), ice.getZ() + offset[1]);
            if (isBank(world.getBlockState(pos))) {
                return Math.sqrt(offset[0] * offset[0] + offset[1] * offset[1]);
            }
        }
        return Double.MAX_VALUE;
    }

    // Plants don't count: each would get a ring of firm ice.
    private static boolean isBank(BlockState state) {
        return state.blocksMovement() && !state.isIn(BlockTags.ICE) && !state.getFluidState().isIn(FluidTags.WATER);
    }
}
