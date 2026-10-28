package fourfootnothing.structuresexpanded.structure;

import net.minecraft.block.BigDripleafBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CaveVines;
import net.minecraft.block.SmallDripleafBlock;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructurePiece;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;

// A lush cave hollowed out around a house (LushCaveStructure): a rounded-square cavern (noisy edge) with a flat floor under the
// house that rises towards the walls, and a ceiling that clears the house's own outline (its top block per column, widened and
// smoothed) by HEADROOM and domes down to the walls. A cave below gets rock filled in under the floor. Then decorated like vanilla lush caves: moss floor with carpets, grass,
// azaleas and dripleaves, clay patches with big dripleaves; moss and rooted dirt ceiling with glow berry vines, hanging roots and
// spore blossoms. Placed before the house, which keeps its own ground layer. All shapes come from position noise, so every
// chunk of the cavern agrees.
public class LushCavernPiece extends StructurePiece {

    public static final int MARGIN = 7;    // cavern beyond the house on each side
    public static final int HEADROOM = 4;  // air over the house's top
    private static final int WIDEN = 3, SMOOTH = 2;
    private static final int FLOOR_RISE = 8;
    private static final int MAX_FILL = 24; // rock filled in under the floor where a cave lies below (less towards the walls)

    private final BlockBox house;
    private final int floor;
    private final int[] tops; // house top above the floor per column of the piece box (-1: none)
    private final long seed;
    private final int[] need; // smoothed ceiling the house needs
    private final SimplexNoiseSampler noise;

    public LushCavernPiece(BlockBox house, int floor, int[] tops, long seed) {
        super(ModStructureTypes.LUSH_CAVERN_PIECE, 0, box(house, floor, tops));
        this.house = house;
        this.floor = floor;
        this.tops = tops;
        this.seed = seed;
        this.noise = new SimplexNoiseSampler(Random.create(seed));
        this.need = need();
    }

    public LushCavernPiece(NbtCompound nbt) {
        super(ModStructureTypes.LUSH_CAVERN_PIECE, nbt);
        this.house = nbt.get("House", BlockBox.CODEC).orElseThrow();
        this.floor = nbt.getInt("Floor", 0);
        this.tops = nbt.getIntArray("Tops").orElseThrow();
        this.seed = nbt.getLong("Seed", 0L);
        this.noise = new SimplexNoiseSampler(Random.create(seed));
        this.need = need();
    }

    public static BlockBox box(BlockBox house, int floor, int[] tops) {
        int maxTop = 0;
        for (int top : tops) {
            maxTop = Math.max(maxTop, top);
        }
        return new BlockBox(house.getMinX() - MARGIN, floor - MAX_FILL - 2, house.getMinZ() - MARGIN,
                house.getMaxX() + MARGIN, floor + maxTop + HEADROOM + 4, house.getMaxZ() + MARGIN);
    }

    @Override
    protected void writeNbt(StructureContext context, NbtCompound nbt) {
        nbt.put("House", BlockBox.CODEC, house);
        nbt.putInt("Floor", floor);
        nbt.putIntArray("Tops", tops);
        nbt.putLong("Seed", seed);
    }

    @Override
    public void generate(StructureWorldAccess world, StructureAccessor structureAccessor, ChunkGenerator chunkGenerator, Random random,
                         BlockBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = Math.max(chunkBox.getMinX(), boundingBox.getMinX()); x <= Math.min(chunkBox.getMaxX(), boundingBox.getMaxX()); x++) {
            for (int z = Math.max(chunkBox.getMinZ(), boundingBox.getMinZ()); z <= Math.min(chunkBox.getMaxZ(), boundingBox.getMaxZ()); z++) {
                column(world, pos, x, z);
            }
        }
    }

    private void column(StructureWorldAccess world, BlockPos.Mutable pos, int x, int z) {
        double rx = house.getBlockCountX() / 2.0 + MARGIN, rz = house.getBlockCountZ() / 2.0 + MARGIN;
        double ux = Math.abs(x - (house.getMinX() + house.getMaxX()) / 2.0) / rx, uz = Math.abs(z - (house.getMinZ() + house.getMaxZ()) / 2.0) / rz;
        double edge = Math.sqrt(Math.sqrt(ux * ux * ux * ux + uz * uz * uz * uz)) * (1 + 0.12 * noise(0, x, z, 0.07)); // rounded square
        if (edge >= 1) {
            return;
        }
        boolean underHouse = house.getMinX() - 1 <= x && x <= house.getMaxX() + 1 && house.getMinZ() - 1 <= z && z <= house.getMaxZ() + 1;
        int floorTop = underHouse ? floor : floor + Math.max(0, (int) Math.round(Math.pow(edge, 6) * FLOOR_RISE + 1.2 * noise(1, x, z, 0.15)));
        int index = index(x, z);
        double dome = (boundingBox.getMaxY() - floor - 3) * Math.sqrt(1 - edge * edge) * (0.85 + 0.15 * noise(2, x, z, 0.06));
        int ceiling = floor + (int) Math.round(Math.max(dome, need[index]) + 1.5 * noise(3, x, z, 0.12));
        ceiling = Math.min(ceiling, boundingBox.getMaxY() - 1);
        if (ceiling <= floorTop + 1) {
            return;
        }
        fillBelow(world, pos, x, floorTop, z, 3 + (int) Math.round((MAX_FILL - 3) * (1 - edge * edge) + 2 * noise(5, x, z, 0.1)));
        for (int y = floorTop + 1; y <= ceiling; y++) {
            if (!world.getBlockState(pos.set(x, y, z)).isOf(Blocks.BEDROCK)) {
                world.setBlockState(pos, Blocks.CAVE_AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
        Random random = Random.create(seed ^ MathHelper.hashCode(x, floor, z));
        if (!underHouse) {
            decorateFloor(world, pos, random, x, floorTop, z, ceiling - floorTop);
        }
        int lowest = tops[index] >= 0 ? floor + tops[index] + 1 : floorTop; // vines stop short of the house's roof
        decorateCeiling(world, pos, random, x, ceiling, z, ceiling - lowest - 1);
    }

    // Open space (air, water, plants) under the floor becomes rock down to solid ground, at most depth blocks: the house never
    // floats over a cave below, which gets a rock shelf over it instead.
    private static void fillBelow(StructureWorldAccess world, BlockPos.Mutable pos, int x, int top, int z, int depth) {
        for (int y = top; y > top - depth && y > world.getBottomY(); y--) {
            BlockState state = world.getBlockState(pos.set(x, y, z));
            if (!state.isAir() && !state.isReplaceable()) {
                return;
            }
            set(world, pos, (y < 0 ? Blocks.DEEPSLATE : Blocks.STONE).getDefaultState());
        }
    }

    private void decorateFloor(StructureWorldAccess world, BlockPos.Mutable pos, Random random, int x, int y, int z, int space) {
        BlockState ground = world.getBlockState(pos.set(x, y, z));
        if (ground.isAir() || !ground.getFluidState().isEmpty() || ground.isOf(Blocks.BEDROCK)) {
            return;
        }
        boolean clay = noise(4, x, z, 0.09) > 0.55;
        set(world, pos, clay ? Blocks.CLAY.getDefaultState() : Blocks.MOSS_BLOCK.getDefaultState());
        pos.set(x, y + 1, z);
        float roll = random.nextFloat();
        if (clay) {
            if (roll < 0.25F) {
                set(world, pos, Blocks.BIG_DRIPLEAF.getDefaultState().with(BigDripleafBlock.FACING, Direction.Type.HORIZONTAL.random(random)));
            }
        } else if (roll < 0.25F) {
            set(world, pos, Blocks.MOSS_CARPET.getDefaultState());
        } else if (roll < 0.33F) {
            set(world, pos, Blocks.SHORT_GRASS.getDefaultState());
        } else if (roll < 0.36F && space >= 2) {
            tall(world, pos, Blocks.TALL_GRASS.getDefaultState(), TallPlantBlock.HALF);
        } else if (roll < 0.39F) {
            set(world, pos, Blocks.AZALEA.getDefaultState());
        } else if (roll < 0.41F) {
            set(world, pos, Blocks.FLOWERING_AZALEA.getDefaultState());
        } else if (roll < 0.44F && space >= 2) {
            tall(world, pos, Blocks.SMALL_DRIPLEAF.getDefaultState().with(SmallDripleafBlock.FACING, Direction.Type.HORIZONTAL.random(random)), SmallDripleafBlock.HALF);
        } else if (roll < 0.46F) {
            set(world, pos, Blocks.BIG_DRIPLEAF.getDefaultState().with(BigDripleafBlock.FACING, Direction.Type.HORIZONTAL.random(random)));
        }
    }

    // The block over the cavern becomes moss (or rooted dirt with roots); glow berry vines hang down as far as `space` allows.
    private void decorateCeiling(StructureWorldAccess world, BlockPos.Mutable pos, Random random, int x, int y, int z, int space) {
        BlockState roof = world.getBlockState(pos.set(x, y + 1, z));
        if (roof.isAir() || !roof.getFluidState().isEmpty() || roof.isOf(Blocks.BEDROCK)) {
            return;
        }
        float roll = random.nextFloat();
        if (roll < 0.08F) {
            set(world, pos, Blocks.ROOTED_DIRT.getDefaultState());
            set(world, pos.set(x, y, z), Blocks.HANGING_ROOTS.getDefaultState());
            return;
        }
        if (roll < 0.7F) {
            set(world, pos, Blocks.MOSS_BLOCK.getDefaultState());
        }
        if (roll < 0.015F) {
            set(world, pos.set(x, y, z), Blocks.SPORE_BLOSSOM.getDefaultState());
        } else if (roll < 0.25F && space >= 1) {
            int length = Math.min(space, 1 + random.nextInt(6));
            for (int i = 0; i < length; i++) {
                BlockState vine = (i == length - 1 ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).getDefaultState();
                set(world, pos.set(x, y - i, z), vine.with(CaveVines.BERRIES, random.nextFloat() < 0.4F));
            }
        }
    }

    private static void tall(StructureWorldAccess world, BlockPos.Mutable pos, BlockState plant, EnumProperty<DoubleBlockHalf> half) {
        set(world, pos, plant.with(half, DoubleBlockHalf.LOWER));
        set(world, pos.move(Direction.UP), plant.with(half, DoubleBlockHalf.UPPER));
    }

    private static void set(StructureWorldAccess world, BlockPos pos, BlockState state) {
        world.setBlockState(pos, state, Block.NOTIFY_LISTENERS);
    }

    // The house's top per column, widened by WIDEN (so walls don't hug it) then box-blurred by SMOOTH, plus HEADROOM.
    private int[] need() {
        int width = boundingBox.getBlockCountX(), depth = boundingBox.getBlockCountZ();
        int[] wide = new int[tops.length], smooth = new int[tops.length];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                int best = -1;
                for (int dx = -WIDEN; dx <= WIDEN; dx++) {
                    for (int dz = -WIDEN; dz <= WIDEN; dz++) {
                        if (x + dx >= 0 && x + dx < width && z + dz >= 0 && z + dz < depth) {
                            best = Math.max(best, tops[(x + dx) * depth + z + dz]);
                        }
                    }
                }
                wide[x * depth + z] = best;
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                int sum = 0, count = 0;
                for (int dx = -SMOOTH; dx <= SMOOTH; dx++) {
                    for (int dz = -SMOOTH; dz <= SMOOTH; dz++) {
                        if (x + dx >= 0 && x + dx < width && z + dz >= 0 && z + dz < depth) {
                            sum += Math.max(0, wide[(x + dx) * depth + z + dz]);
                            count++;
                        }
                    }
                }
                int own = tops[x * depth + z];
                smooth[x * depth + z] = wide[x * depth + z] < 0 ? 0 : Math.max(own + HEADROOM, Math.round((float) sum / count) + HEADROOM);
            }
        }
        return smooth;
    }

    private int index(int x, int z) {
        return (x - boundingBox.getMinX()) * boundingBox.getBlockCountZ() + (z - boundingBox.getMinZ());
    }

    private double noise(int layer, int x, int z, double scale) {
        return noise.sample(x * scale + layer * 1000.0, z * scale);
    }
}
