package fourfootnothing.structuresexpanded.structure;

import fourfootnothing.structuresexpanded.world.StructureClearance;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructurePiece;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.TreeConfiguredFeatures;

// A lush ring around a flat_land structure with "lush_surroundings" (the Nature's Followers' house): azalea and oak trees grown
// tightly round it, moss with moss carpets, azaleas and little azalea-leaf bushes, all thinning out over RING blocks. Vanilla trees
// stay out of the ring (StructureClearance counts it as ours), these are let through. Low ground by the walls is built up first.
// Every roll comes from the column, so all chunks agree. Its box takes no part in terrain blending (StructureWeightSamplerMixin).
public class LushSurroundingsPiece extends StructurePiece {

    private static final int RING = 9;
    private static final int TREE_ROOM = 2;    // no trunks right against the walls
    private static final float TREES = 0.09F;  // chance of a trunk per column next to the house, less further out
    private static final float OAK = 0.4F;     // share of oaks among them (the rest azaleas)
    private static final int MAX_STEP = 12;    // ground further than this above / below the house floor is left alone (cliffs)

    private final BlockBox house;
    private final int level; // the ground the house stands on (its top ground block)
    private final long seed;

    public LushSurroundingsPiece(BlockBox house, int level, long seed) {
        super(ModStructureTypes.LUSH_SURROUNDINGS_PIECE, 0, new BlockBox(house.getMinX() - RING, house.getMinY() - MAX_STEP - 1,
                house.getMinZ() - RING, house.getMaxX() + RING, house.getMinY() + MAX_STEP + 24, house.getMaxZ() + RING));
        this.house = house;
        this.level = level;
        this.seed = seed;
    }

    public LushSurroundingsPiece(NbtCompound nbt) {
        super(ModStructureTypes.LUSH_SURROUNDINGS_PIECE, nbt);
        this.house = nbt.get("House", BlockBox.CODEC).orElseThrow();
        this.level = nbt.getInt("Level", house.getMinY());
        this.seed = nbt.getLong("Seed", 0L);
    }

    @Override
    protected void writeNbt(StructureContext context, NbtCompound nbt) {
        nbt.put("House", BlockBox.CODEC, house);
        nbt.putInt("Level", level);
        nbt.putLong("Seed", seed);
    }

    @Override
    public void generate(StructureWorldAccess world, StructureAccessor structureAccessor, ChunkGenerator chunkGenerator, Random random,
                         BlockBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        int minX = Math.max(chunkBox.getMinX(), boundingBox.getMinX()), maxX = Math.min(chunkBox.getMaxX(), boundingBox.getMaxX());
        int minZ = Math.max(chunkBox.getMinZ(), boundingBox.getMinZ()), maxZ = Math.min(chunkBox.getMaxZ(), boundingBox.getMaxZ());
        for (int pass = 0; pass < 2; pass++) { // ground first, then trees over it
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    int distance = Math.max(Math.max(house.getMinX() - x, x - house.getMaxX()), Math.max(house.getMinZ() - z, z - house.getMaxZ()));
                    if (distance < 1) {
                        continue; // the house itself
                    }
                    BlockPos ground = ground(world, x, z);
                    if (ground != null) {
                        Random column = Random.create(seed ^ MathHelper.hashCode(x, pass, z));
                        float near = 1 - (distance - 1) / (float) RING; // 1 by the walls, 0 at the ring's edge
                        if (pass == 0) {
                            decorate(world, column, raise(world, ground, distance), near);
                        } else if (distance >= TREE_ROOM && column.nextFloat() < TREES * near) {
                            tree(world, chunkGenerator, column, ground.up());
                        }
                    }
                }
            }
        }
    }

    // Low ground by the walls is built up to the house's level, sloping back down one block every two blocks out (no step or
    // ditch round the house); grass on top, dirt under it.
    private BlockPos raise(StructureWorldAccess world, BlockPos ground, int distance) {
        int target = level - (distance - 1) / 2;
        if (ground.getY() >= target) {
            return ground;
        }
        for (int y = ground.getY(); y < target; y++) {
            world.setBlockState(ground.withY(y), Blocks.DIRT.getDefaultState(), Block.NOTIFY_LISTENERS);
        }
        BlockPos top = ground.withY(target);
        world.setBlockState(top, Blocks.GRASS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
        return top;
    }

    private void decorate(StructureWorldAccess world, Random random, BlockPos ground, float near) {
        if (random.nextFloat() >= 0.85F * near + 0.1F) {
            return;
        }
        world.setBlockState(ground, Blocks.MOSS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
        BlockPos above = ground.up();
        if (!world.isAir(above)) {
            return;
        }
        float roll = random.nextFloat();
        if (roll < 0.35F) {
            world.setBlockState(above, Blocks.MOSS_CARPET.getDefaultState(), Block.NOTIFY_LISTENERS);
        } else if (roll < 0.41F) {
            world.setBlockState(above, (random.nextBoolean() ? Blocks.AZALEA : Blocks.FLOWERING_AZALEA).getDefaultState(), Block.NOTIFY_LISTENERS);
        } else if (roll < 0.45F) {
            bush(world, random, above);
        }
    }

    // A little cross of persistent azalea leaves, 1-2 high in the middle.
    private static void bush(StructureWorldAccess world, Random random, BlockPos at) {
        int height = 1 + random.nextInt(2);
        for (BlockPos pos : new BlockPos[]{at, at.north(), at.south(), at.east(), at.west()}) {
            for (int y = 0; y < (pos.equals(at) ? height : 1); y++) {
                if (world.isAir(pos.up(y))) {
                    world.setBlockState(pos.up(y), (random.nextFloat() < 0.35F ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES).getDefaultState()
                            .with(LeavesBlock.PERSISTENT, true), Block.NOTIFY_LISTENERS);
                }
            }
        }
    }

    // Vanilla's grown azalea or oak; it gives up by itself where there isn't room.
    private static void tree(StructureWorldAccess world, ChunkGenerator generator, Random random, BlockPos at) {
        RegistryKey<ConfiguredFeature<?, ?>> kind = random.nextFloat() < OAK ? TreeConfiguredFeatures.OAK : TreeConfiguredFeatures.AZALEA_TREE;
        world.getRegistryManager().getOrThrow(RegistryKeys.CONFIGURED_FEATURE).getOptional(kind)
                .ifPresent(tree -> StructureClearance.allowing(() -> tree.value().generate(world, generator, random, at)));
    }

    // The column's top soil block (grass, dirt, moss...) with nothing wet on it, near the house's floor height; else null.
    private BlockPos ground(StructureWorldAccess world, int x, int z) {
        BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).down();
        BlockState state = world.getBlockState(top);
        boolean soil = state.isIn(BlockTags.DIRT) || state.isOf(Blocks.MOSS_BLOCK);
        return soil && world.getFluidState(top.up()).isEmpty() && Math.abs(top.getY() - level) <= MAX_STEP ? top : null;
    }
}
