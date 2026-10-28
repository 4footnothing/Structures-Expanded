package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.jetbrains.annotations.Nullable;

// River bed patches, layered by how deep the water is over the bed: tuff in the deepest part, then (mostly) mud, then clay,
// then packed mud with the banks keeping the biome's grass (muddy patches) or sand the rest of the way up and over the low
// banks (sandy patches). The top layer on land is always grass or sand. A ragged circle around a spot in the river; only the natural bed is changed.
public class RiverBedFeature extends Feature<DefaultFeatureConfig> {

    private static final int MIN_RADIUS = 12, MAX_RADIUS = 16; // 16 = as far as a feature may write from its origin
    private static final float SANDY_CHANCE = 0.4F;
    private static final int TUFF_DEPTH = 7, MUD_DEPTH = 3, CLAY_DEPTH = 2; // water at least this deep over the bed
    private static final int SANDY_BANK = 2;                               // sandy patches also cover dry banks this far above the water

    public RiverBedFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        if (!world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_WORLDGEN)) {
            return false; // vanilla river beds
        }
        Random random = context.getRandom();
        BlockPos centre = context.getOrigin();
        BlockPos floor = world.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG, centre).down();
        if (!world.getFluidState(floor.up()).isIn(FluidTags.WATER)) {
            return false; // the spot isn't in the river
        }
        int waterTop = world.getTopPosition(Heightmap.Type.WORLD_SURFACE_WG, centre).getY() - 1;
        int radius = MIN_RADIUS + random.nextInt(MAX_RADIUS - MIN_RADIUS + 1);
        boolean sandy = random.nextFloat() < SANDY_CHANCE;
        boolean changed = false;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (Math.sqrt(dx * dx + dz * dz) > radius * (0.7 + 0.3 * random.nextFloat())) {
                    continue; // ragged edge
                }
                BlockPos bed = world.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG, centre.add(dx, 0, dz)).down();
                boolean underwater = world.getFluidState(bed.up()).isIn(FluidTags.WATER);
                Block layer = layer(underwater ? waterTop - bed.getY() : 0, underwater ? 0 : bed.getY() - waterTop, sandy);
                if (layer == null) {
                    continue; // a high bank: the biome's own ground stays
                }
                for (BlockPos pos : new BlockPos[] {bed, bed.down()}) { // two layers deep so the sides don't show the old bed
                    if (isBed(world.getBlockState(pos))) {
                        setBlockState(world, pos, layer.getDefaultState());
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    // depth: water over an underwater bed; bank: height of a dry bed above the water.
    @Nullable
    private static Block layer(int depth, int bank, boolean sandy) {
        if (depth >= TUFF_DEPTH) {
            return Blocks.TUFF;
        }
        if (depth >= MUD_DEPTH) {
            return Blocks.MUD;
        }
        if (depth >= CLAY_DEPTH) {
            return Blocks.CLAY;
        }
        if (sandy) {
            return bank <= SANDY_BANK ? Blocks.SAND : null;
        }
        return depth == 1 ? Blocks.PACKED_MUD : null; // muddy patches leave the banks' grass alone
    }

    private static boolean isBed(BlockState state) {
        return state.isIn(BlockTags.DIRT) || state.isOf(Blocks.SAND) || state.isOf(Blocks.GRAVEL) || state.isOf(Blocks.CLAY)
                || state.isIn(BlockTags.BASE_STONE_OVERWORLD);
    }
}
