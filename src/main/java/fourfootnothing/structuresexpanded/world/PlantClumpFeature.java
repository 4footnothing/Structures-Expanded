package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.block.LilyPadStemBlock;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.BigDripleafBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.FlowerbedBlock;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.floatprovider.ConstantFloatProvider;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.floatprovider.FloatProvider;
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.FeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;
import net.minecraft.world.gen.stateprovider.BlockStateProvider;

import java.util.Optional;
import java.util.Set;

// Places a small clump of one plant: on land, in 1-block-deep water by the shore, on land right at the water's edge, or on the water by the shore.
public class PlantClumpFeature extends Feature<PlantClumpFeature.Config> {

    public enum Placement implements StringIdentifiable {
        LAND("land"),                  // anywhere on the ground
        SHALLOW_WATER("shallow_water"), // in still water exactly 1 deep, first plant near the shore (cattails)
        SHORE("shore"),                // on land within SHORE_DISTANCE of water (ficinia)
        RIVER_BANK("river_bank"),      // like shore, but the water may also lie one below the ground (sword grass)
        SHORE_WATER("shore_water"),    // like shallow_water, but every plant has land within SHORE_DISTANCE (dripleaves)
        SHORE_SURFACE("shore_surface"), // on top of still water of any depth with land within SHORE_DISTANCE (lily pads)
        CROP("crop");                  // wild crop patches: on grass or dirt, through grass that grew there, crops (CropBlock) get dry farmland under them

        public static final Codec<Placement> CODEC = StringIdentifiable.createCodec(Placement::values);
        private final String name;

        Placement(String name) {
            this.name = name;
        }

        @Override
        public String asString() {
            return name;
        }
    }

    // plant: block to place (tall plants get both halves), count: plants per clump, radius: clump size.
    // flower + flower_share: this share of the clump (rolled once per clump) is the flower instead (lily pads with flowers).
    // outer_plant: takes over from plant and flower towards the clump's rim, and a stacking plant gets smaller there (lily pad bunches).
    public record Config(BlockStateProvider plant, IntProvider count, int radius, Placement placement,
                         Optional<BlockStateProvider> flower, FloatProvider flowerShare, Optional<BlockStateProvider> outerPlant) implements FeatureConfig {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.TYPE_CODEC.fieldOf("plant").forGetter(Config::plant),
                IntProvider.createValidatingCodec(1, 32).fieldOf("count").forGetter(Config::count),
                Codec.intRange(1, 7).fieldOf("radius").forGetter(Config::radius),
                Placement.CODEC.optionalFieldOf("placement", Placement.LAND).forGetter(Config::placement),
                BlockStateProvider.TYPE_CODEC.optionalFieldOf("flower").forGetter(Config::flower),
                FloatProvider.createValidatedCodec(0, 1).optionalFieldOf("flower_share", ConstantFloatProvider.ZERO).forGetter(Config::flowerShare),
                BlockStateProvider.TYPE_CODEC.optionalFieldOf("outer_plant").forGetter(Config::outerPlant)
        ).apply(instance, Config::new));
    }

    private static final int START_SEARCH_TRIES = 16; // spots tried to find water / shore for the first plant
    private static final int START_SEARCH_RADIUS = 6;
    private static final int SHORE_DISTANCE = 2;      // "near the water's edge" = within this many blocks
    private static final double OUTER_FROM = 0.35, OUTER_ALL = 0.8; // share of the radius where outer_plant starts, and where nothing else is left
    private static final Set<Block> TILLABLE = Set.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL); // ground a crop clump grows on

    public PlantClumpFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<Config> context) {
        StructureWorldAccess world = context.getWorld();
        Random random = context.getRandom();
        Config config = context.getConfig();
        if (!world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_PLANTS)) {
            return false; // Custom Plants turned off for this world
        }
        BlockPos centre = config.placement() == Placement.LAND || config.placement() == Placement.CROP ? context.getOrigin() : findStart(world, random, config, context.getOrigin());
        if (centre == null) {
            return false;
        }
        int wanted = config.count().get(random);
        float flowerShare = config.flowerShare().get(random);
        int placed = 0;
        for (int attempt = 0; attempt < wanted * 4 && placed < wanted; attempt++) {
            BlockPos pos = attempt == 0 && config.placement() != Placement.LAND && config.placement() != Placement.CROP ? centre : surface(world, centre.add(
                    random.nextInt(config.radius() * 2 + 1) - config.radius(), 0, random.nextInt(config.radius() * 2 + 1) - config.radius()));
            if (config.placement() == Placement.CROP) {
                pos = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, pos); // the ground under trees and the grass that grew there first
            }
            BlockPos at = target(config.placement(), pos);
            double out = Math.hypot(pos.getX() - centre.getX(), pos.getZ() - centre.getZ()) / config.radius();
            BlockState state;
            if (config.outerPlant().isPresent() && random.nextDouble() < (out - OUTER_FROM) / (OUTER_ALL - OUTER_FROM)) {
                state = config.outerPlant().get().get(random, at);
                if (state.contains(FlowerbedBlock.FLOWER_AMOUNT)) {
                    state = state.with(FlowerbedBlock.FLOWER_AMOUNT, MathHelper.clamp(6 - (int) (out * 4) - random.nextInt(2), 1, 4));
                }
            } else {
                state = (config.flower().isPresent() && random.nextFloat() < flowerShare ? config.flower().get() : config.plant()).get(random, at);
            }
            if (fits(world, config.placement(), pos) && place(world, random, state, at, config.placement())) {
                placed++;
            }
        }
        return placed > 0;
    }

    // A first spot next to the shore (water mode) or right at the water's edge (shore mode).
    private static BlockPos findStart(StructureWorldAccess world, Random random, Config config, BlockPos origin) {
        for (int i = 0; i < START_SEARCH_TRIES; i++) {
            BlockPos spot = surface(world, origin.add(random.nextInt(START_SEARCH_RADIUS * 2 + 1) - START_SEARCH_RADIUS, 0,
                    random.nextInt(START_SEARCH_RADIUS * 2 + 1) - START_SEARCH_RADIUS));
            boolean ok = config.placement() == Placement.SHORE || config.placement() == Placement.RIVER_BANK || config.placement() == Placement.SHORE_SURFACE
                    ? fits(world, config.placement(), spot) : isShallowWater(world, spot) && nearLand(world, spot);
            BlockPos at = target(config.placement(), spot);
            if (ok && config.plant().get(random, at).canPlaceAt(world, at)) {
                return spot;
            }
        }
        return null;
    }

    // Where the plant goes for a surface spot: on top of the water for shore_surface, else the spot itself.
    private static BlockPos target(Placement placement, BlockPos pos) {
        return placement == Placement.SHORE_SURFACE ? pos.up() : pos;
    }

    private static boolean fits(StructureWorldAccess world, Placement placement, BlockPos pos) {
        return switch (placement) {
            case LAND -> isOpen(world, pos);
            case SHALLOW_WATER -> isShallowWater(world, pos);
            case SHORE -> isOpen(world, pos) && nearWater(world, pos.down());
            case RIVER_BANK -> isOpen(world, pos) && (nearWater(world, pos.down()) || nearWater(world, pos.down(2)));
            case SHORE_WATER -> isShallowWater(world, pos) && nearLand(world, pos);
            case SHORE_SURFACE -> world.getBlockState(pos).isOf(Blocks.WATER) && world.getFluidState(pos).isStill()
                    && world.isAir(pos.up()) && nearLand(world, pos);
            case CROP -> (world.isAir(pos) || isPlant(world.getBlockState(pos))) && TILLABLE.contains(world.getBlockState(pos.down()).getBlock());
        };
    }

    private static boolean place(StructureWorldAccess world, Random random, BlockState state, BlockPos pos, Placement placement) {
        if (placement == Placement.CROP) {
            if (isPlant(world.getBlockState(pos.up()))) {
                world.setBlockState(pos.up(), Blocks.AIR.getDefaultState(), 2); // top half of tall grass / large fern
            }
            if (state.getBlock() instanceof CropBlock) {
                world.setBlockState(pos.down(), Blocks.FARMLAND.getDefaultState(), 2); // dry; stays farmland while a crop is on it
            }
        } else if (!state.canPlaceAt(world, pos)) {
            return false;
        }
        if (state.getBlock() instanceof BigDripleafBlock) {
            BigDripleafBlock.grow(world, random, pos, Direction.Type.HORIZONTAL.random(random)); // 2-5 tall stem (waterlogged in water) + leaf
        } else if (state.getBlock() instanceof TallPlantBlock) {
            if (!world.isAir(pos.up())) {
                return false;
            }
            TallPlantBlock.placeAt(world, state, pos, 2); // both halves, waterlogged where in water
        } else {
            world.setBlockState(pos, state, 2);
            LilyPadStemBlock.grow(world, pos, random); // lily pads only
        }
        return true;
    }

    // Air, or short grass / fern our plant can grow over (grass patches generate first).
    private static boolean isOpen(StructureWorldAccess world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.isAir() || state.isOf(Blocks.SHORT_GRASS) || state.isOf(Blocks.FERN);
    }

    // Grass, ferns and the like (replaceable, dry), which a crop may replace.
    private static boolean isPlant(BlockState state) {
        return !state.isAir() && state.isReplaceable() && state.getFluidState().isEmpty();
    }

    // Land: first air block above the ground. Water: the top water block.
    private static BlockPos surface(StructureWorldAccess world, BlockPos column) {
        BlockPos top = world.getTopPosition(Heightmap.Type.WORLD_SURFACE_WG, column);
        return world.getFluidState(top.down()).isIn(FluidTags.WATER) ? top.down() : top;
    }

    // A plain still-water block, exactly 1 deep, with air above.
    private static boolean isShallowWater(StructureWorldAccess world, BlockPos pos) {
        return world.getBlockState(pos).isOf(Blocks.WATER) && world.getFluidState(pos).isStill()
                && world.isAir(pos.up()) && !world.getFluidState(pos.down()).isIn(FluidTags.WATER);
    }

    // Solid land at this level within SHORE_DISTANCE blocks.
    private static boolean nearLand(StructureWorldAccess world, BlockPos pos) {
        for (Direction direction : Direction.Type.HORIZONTAL) {
            for (int d = 1; d <= SHORE_DISTANCE; d++) {
                BlockPos side = pos.offset(direction, d);
                if (world.getFluidState(side).isEmpty() && world.getBlockState(side).isSolidBlock(world, side)) {
                    return true;
                }
            }
        }
        return false;
    }

    // Water beside this ground block within SHORE_DISTANCE blocks.
    private static boolean nearWater(StructureWorldAccess world, BlockPos ground) {
        for (Direction direction : Direction.Type.HORIZONTAL) {
            for (int d = 1; d <= SHORE_DISTANCE; d++) {
                if (world.getFluidState(ground.offset(direction, d)).isIn(FluidTags.WATER)) {
                    return true;
                }
            }
        }
        return false;
    }
}
