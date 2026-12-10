package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.TreeConfiguredFeatures;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.jetbrains.annotations.Nullable;

// Swamps, mangrove swamps and jungles above lush caves: a ragged moss patch with one to three low azalea bushes (plain and flowering leaves)
// and a few azalea and flowering azalea saplings around them, sometimes an azalea tree. Every block follows the ground, nothing floats.
// anywhere: the lush jungle's (any column of it, no lush caves needed).
public class LushBushFeature extends Feature<DefaultFeatureConfig> {

    private static final int PATCH_RADIUS = 3;
    private static final float FLOWERING = 0.35F; // share of flowering leaves and saplings
    private static final float CARPET = 0.25F;    // moss blocks that also get a moss carpet
    private static final int CAVE_SEARCH_STEP = 8; // biome samples down the column looking for lush caves
    private static final float TREE_CHANCE = 0.35F; // patches that also try an azalea tree
    private static final float BOUGAINVILLEA_CHANCE = 0.2F; // patches that also try a bougainvillea vine
    private static final RegistryKey<ConfiguredFeature<?, ?>> BOUGAINVILLEA = RegistryKey.of(RegistryKeys.CONFIGURED_FEATURE, Identifier.of("structuresexpanded", "bougainvillea"));

    private final boolean anywhere;

    public LushBushFeature(boolean anywhere) {
        super(DefaultFeatureConfig.CODEC);
        this.anywhere = anywhere;
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        Random random = context.getRandom();
        if (!world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_PLANTS)) {
            return false; // Custom Plants turned off for this world
        }
        BlockPos centre = ground(world, context.getOrigin());
        if (centre == null || !anywhere && !lushCavesBelow(world, centre)) {
            return false;
        }
        moss(world, random, centre);
        if (random.nextFloat() < TREE_CHANCE) {
            BlockPos at = ground(world, centre.add(random.nextInt(7) - 3, 0, random.nextInt(7) - 3));
            if (at != null) { // vanilla's azalea tree; it gives up by itself where there isn't room
                world.getRegistryManager().getOrThrow(RegistryKeys.CONFIGURED_FEATURE).getOptional(TreeConfiguredFeatures.AZALEA_TREE)
                        .ifPresent(tree -> tree.value().generate(world, context.getGenerator(), random, at.up()));
            }
        }
        if (random.nextFloat() < BOUGAINVILLEA_CHANCE) {
            BlockPos at = ground(world, centre.add(random.nextInt(7) - 3, 0, random.nextInt(7) - 3));
            if (at != null) {
                world.getRegistryManager().getOrThrow(RegistryKeys.CONFIGURED_FEATURE).getOptional(BOUGAINVILLEA)
                        .ifPresent(vine -> vine.value().generate(world, context.getGenerator(), random, at.up()));
            }
        }
        int bushes = 1 + random.nextInt(3);
        for (int i = 0; i < bushes; i++) {
            BlockPos at = i == 0 ? centre : ground(world, centre.add(random.nextInt(5) - 2, 0, random.nextInt(5) - 2));
            if (at != null) {
                bush(world, random, at);
            }
        }
        int saplings = 1 + random.nextInt(3);
        for (int attempt = 0; attempt < 12 && saplings > 0; attempt++) {
            BlockPos at = ground(world, centre.add(random.nextInt(PATCH_RADIUS * 2 + 1) - PATCH_RADIUS, 0, random.nextInt(PATCH_RADIUS * 2 + 1) - PATCH_RADIUS));
            BlockState sapling = (random.nextFloat() < FLOWERING ? Blocks.FLOWERING_AZALEA : Blocks.AZALEA).getDefaultState();
            if (at != null && world.isAir(at.up()) && sapling.canPlaceAt(world, at.up())) {
                setBlockState(world, at.up(), sapling);
                saplings--;
            }
        }
        return true;
    }

    // Moss replaces the ground in a rough circle, thinning out towards the edge.
    private void moss(StructureWorldAccess world, Random random, BlockPos centre) {
        for (int dx = -PATCH_RADIUS; dx <= PATCH_RADIUS; dx++) {
            for (int dz = -PATCH_RADIUS; dz <= PATCH_RADIUS; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > PATCH_RADIUS + 0.5 || random.nextFloat() < distance / (PATCH_RADIUS + 1)) {
                    continue;
                }
                BlockPos at = ground(world, centre.add(dx, 0, dz));
                if (at == null || Math.abs(at.getY() - centre.getY()) > 2) {
                    continue;
                }
                setBlockState(world, at, Blocks.MOSS_BLOCK.getDefaultState());
                if (random.nextFloat() < CARPET && world.isAir(at.up())) {
                    setBlockState(world, at.up(), Blocks.MOSS_CARPET.getDefaultState());
                }
            }
        }
    }

    // A low clump: a cross of leaves 1-2 high, corners sometimes filled at 1 high; each column sits on its own ground.
    private void bush(StructureWorldAccess world, Random random, BlockPos at) {
        int height = 1 + random.nextInt(2);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean corner = dx != 0 && dz != 0;
                if (corner && random.nextBoolean()) {
                    continue;
                }
                BlockPos ground = ground(world, at.add(dx, 0, dz));
                if (ground == null || Math.abs(ground.getY() - at.getY()) > 1) {
                    continue;
                }
                int top = corner ? 1 : dx == 0 && dz == 0 ? height : Math.max(1, height - random.nextInt(2));
                for (int y = 1; y <= top; y++) {
                    BlockPos pos = ground.up(y);
                    BlockState state = world.getBlockState(pos);
                    if (state.isAir() || state.isReplaceable()) {
                        setBlockState(world, pos, (random.nextFloat() < FLOWERING ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES)
                                .getDefaultState().with(LeavesBlock.PERSISTENT, true)); // no log nearby, so they'd decay otherwise
                    }
                }
                ModFeatures.dropLoose(world, ground.mutableCopy(), ground.getY() + top + 1, ground.getY() + top + 1); // a tall grass's top over the leaves
            }
        }
    }

    // Top solid ground block of the column if it's soil with no water on it (grass, dirt, moss...).
    @Nullable
    private static BlockPos ground(StructureWorldAccess world, BlockPos pos) {
        BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, pos); // sees through jungle canopies; water tops fail the soil check
        return isSoil(world.getBlockState(top.down())) && world.getFluidState(top).isEmpty() ? top.down() : null;
    }

    private static boolean lushCavesBelow(StructureWorldAccess world, BlockPos ground) {
        for (int y = ground.getY() - CAVE_SEARCH_STEP; y > world.getBottomY(); y -= CAVE_SEARCH_STEP) {
            if (world.getBiome(new BlockPos(ground.getX(), y, ground.getZ())).matchesKey(BiomeKeys.LUSH_CAVES)) {
                return true;
            }
        }
        return false;
    }
}
