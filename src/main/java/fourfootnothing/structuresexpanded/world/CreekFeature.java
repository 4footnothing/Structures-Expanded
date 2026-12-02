package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.block.TallSeagrassBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.List;

// The creeks (Creeks, biome creek): in raw generation, once every overworld chunk (ModFeatures), every column of it on or by a creek is cut:
// water 1-2 deep up to sea level (y 62) on a bed of mud, clay, gravel, sand and dirt, then banks climbing back up to the ground (1 block
// a block for 2 blocks, then 0.7: a valley through higher ground, closing round a creek's dry head too); mud on the low banks in patches. Then, as rivers have them: sea grass, lily pads,
// sugar cane on the banks at the water's level, sword grass (short grass without Custom Plants) along the water. A plain creek (Creeks.Hit) is a small
// vanilla river: a bed of sand, gravel, clay and dirt, no mud, lily pads or sugar cane. Only where the ground
// stands over the water; never in or by a structure. Plants a neighbour chunk already grew on a cut column go with it. The _WG
// heightmaps are brought up to date, the later features place by them.
public class CreekFeature extends Feature<DefaultFeatureConfig> {

    private static final int STRUCTURE_GAP = 3, NONE = Integer.MIN_VALUE;
    private static final double STEEP = 2, SLOPE = 0.7; // the banks' first blocks rise 1 a block, then SLOPE a block
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0xBEDL));
    private static final Block[] BED = {Blocks.MUD, Blocks.CLAY, Blocks.GRAVEL, Blocks.SAND, Blocks.DIRT}, PLAIN_BED = {Blocks.CLAY, Blocks.GRAVEL, Blocks.SAND, Blocks.SAND, Blocks.DIRT};

    public CreekFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        long seed = ModBiomes.seed();
        MultiNoiseUtil.MultiNoiseSampler noise = world.toServerWorld().getChunkManager().getNoiseConfig().getMultiNoiseSampler();
        Creeks.Land land = new Creeks.Land(seed, noise.depth(), noise.temperature(), noise.humidity(), noise.continentalness(), noise.erosion(), noise.weirdness());
        List<BlockBox> structures = null; // looked up once a column needs cutting (most chunks have no creek)
        Chunk own = world.getChunk(chunk.x, chunk.z);
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int[] bed = new int[256], bank = new int[256]; // per column: the water's bed, or the cut bank's top (NONE: untouched)
        boolean[] plain = new boolean[256];
        boolean changed = false;
        for (int i = 0; i < 256; i++) {
            int x = chunk.getStartX() + (i >> 4), z = chunk.getStartZ() + (i & 15);
            bed[i] = bank[i] = NONE;
            Creeks.Hit hit = Creeks.find(land, x, z);
            plain[i] = hit.plain();
            double distance = hit.distance(), width = hit.halfWidth();
            int top = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z) - 1;
            double wet = width >= 0.5 ? width : 0; // a dry head has no water, but the valley still closes round it
            int cut = Creeks.WATER_TOP + bank(distance - wet);
            if (distance >= Creeks.REACH || top < Creeks.WATER_TOP || distance >= wet && cut >= top) { // ground at y 62 is dry: cut it, or it walls the creek off
                continue;
            }
            if (structures == null) {
                structures = world instanceof ChunkRegion region ? StructureClearance.pieceBoxes(region, chunk) : List.of();
            }
            if (nearStructure(structures, x, z, top)) {
                continue;
            }
            int highest = top; // the column's top before the cut, plants included
            for (BlockState above; !(above = world.getBlockState(pos.set(x, highest + 1, z))).isAir() && above.getFluidState().isEmpty()
                    && above.getCollisionShape(world, pos).isEmpty(); highest++) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2); // grass, flowers: they'd float
            }
            BlockState surface = world.getBlockState(pos.set(x, top, z));
            changed = true;
            if (distance < wet) { // water: 2 deep in the middle half, 1 at the sides
                bed[i] = Creeks.WATER_TOP - (distance < wet / 2 ? 2 : 1);
                for (int y = top; y > bed[i]; y--) {
                    world.setBlockState(pos.setY(y), (y > Creeks.WATER_TOP ? Blocks.AIR : Blocks.WATER).getDefaultState(), 2);
                }
                double kind = 0.5 + 0.5 * NOISE.sample(x / 7.0, z / 7.0);
                Block[] beds = plain[i] ? PLAIN_BED : BED;
                world.setBlockState(pos.setY(bed[i]), beds[Math.min(beds.length - 1, (int) (kind * beds.length))].getDefaultState(), 2);
                for (Direction side : Direction.Type.HORIZONTAL) { // a cave beside or under the water would drain it
                    for (int y = bed[i] + 1; y <= Creeks.WATER_TOP; y++) {
                        if (world.isAir(pos.set(x, y, z).move(side))) {
                            world.setBlockState(pos, Blocks.DIRT.getDefaultState(), 2);
                        }
                    }
                }
                if (world.isAir(pos.set(x, bed[i] - 1, z))) {
                    world.setBlockState(pos, Blocks.DIRT.getDefaultState(), 2);
                }
            } else { // bank: the ground stepped down towards the water, its own top block kept (mud in patches low down)
                bank[i] = cut;
                for (int y = top; y > bank[i]; y--) {
                    world.setBlockState(pos.setY(y), Blocks.AIR.getDefaultState(), 2);
                }
                boolean mud = !plain[i] && bank[i] <= Creeks.WATER_TOP + 1 && NOISE.sample(x / 9.0 + 40.5, z / 9.0) > 0.25;
                world.setBlockState(pos.setY(bank[i]), mud ? Blocks.MUD.getDefaultState()
                        : surface.isIn(BlockTags.DIRT) || surface.isIn(BlockTags.SAND) ? surface : Blocks.GRASS_BLOCK.getDefaultState(), 2);
            }
            for (Heightmap.Type type : new Heightmap.Type[] {Heightmap.Type.WORLD_SURFACE_WG, Heightmap.Type.OCEAN_FLOOR_WG}) {
                own.getHeightmap(type).trackUpdate(x & 15, highest, z & 15, world.getBlockState(pos.set(x, highest, z)));
            }
        }
        if (changed) {
            plant(world, chunk, bed, bank, plain, context.getRandom(), world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_PLANTS));
        }
        return changed;
    }

    private static void plant(StructureWorldAccess world, ChunkPos chunk, int[] bed, int[] bank, boolean[] plain, Random random, boolean customPlants) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int i = 0; i < 256; i++) {
            int x = chunk.getStartX() + (i >> 4), z = chunk.getStartZ() + (i & 15);
            float roll = random.nextFloat();
            if (bed[i] != NONE) {
                boolean deep = bed[i] < Creeks.WATER_TOP - 1;
                if (roll < 0.05F && !plain[i]) {
                    world.setBlockState(pos.set(x, Creeks.WATER_TOP + 1, z), Blocks.LILY_PAD.getDefaultState(), 2);
                } else if (deep && roll < 0.12F) {
                    world.setBlockState(pos.set(x, bed[i] + 1, z), Blocks.TALL_SEAGRASS.getDefaultState().with(TallSeagrassBlock.HALF, DoubleBlockHalf.LOWER), 2);
                    world.setBlockState(pos.set(x, bed[i] + 2, z), Blocks.TALL_SEAGRASS.getDefaultState().with(TallSeagrassBlock.HALF, DoubleBlockHalf.UPPER), 2);
                } else if (roll < 0.4F) {
                    world.setBlockState(pos.set(x, bed[i] + 1, z), Blocks.SEAGRASS.getDefaultState(), 2);
                }
                continue;
            }
            if (bank[i] == NONE || !besideWater(bed, i, 3) || !world.isAir(pos.set(x, bank[i] + 1, z))) {
                continue;
            }
            BlockState ground = world.getBlockState(pos.set(x, bank[i], z));
            if (!plain[i] && bank[i] == Creeks.WATER_TOP && besideWater(bed, i, 1) && roll < 0.14F && (ground.isIn(BlockTags.DIRT) || ground.isIn(BlockTags.SAND))) {
                for (int y = 1, height = 1 + random.nextInt(3); y <= height; y++) {
                    world.setBlockState(pos.set(x, bank[i] + y, z), Blocks.SUGAR_CANE.getDefaultState(), 2);
                }
            } else if (ground.isOf(Blocks.GRASS_BLOCK) && roll < 0.45F) {
                if (roll < 0.06F && world.isAir(pos.set(x, bank[i] + 2, z))) {
                    TallPlantBlock.placeAt(world, Blocks.TALL_GRASS.getDefaultState(), pos.set(x, bank[i] + 1, z), 2);
                } else {
                    world.setBlockState(pos.set(x, bank[i] + 1, z), (customPlants && roll < 0.35F ? ModBlocks.SWORD_GRASS : Blocks.SHORT_GRASS).getDefaultState(), 2);
                }
            }
        }
    }

    // How far over the water a bank this many blocks past it stands.
    private static int bank(double past) {
        return (int) (past <= STEEP ? past : STEEP + (past - STEEP) * SLOPE);
    }

    // A water column of this chunk lies within reach (in each direction, the chunk's own columns only).
    private static boolean besideWater(int[] bed, int i, int reach) {
        int x = i >> 4, z = i & 15;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int nx = x + dx, nz = z + dz;
                if (Math.abs(dx) + Math.abs(dz) <= reach && nx >= 0 && nx < 16 && nz >= 0 && nz < 16 && bed[nx << 4 | nz] != NONE) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean nearStructure(List<BlockBox> boxes, int x, int z, int top) {
        for (BlockBox box : boxes) {
            if (x >= box.getMinX() - STRUCTURE_GAP && x <= box.getMaxX() + STRUCTURE_GAP && z >= box.getMinZ() - STRUCTURE_GAP && z <= box.getMaxZ() + STRUCTURE_GAP
                    && box.getMaxY() >= Creeks.WATER_TOP - 4 && box.getMinY() <= top + 4) {
                return true;
            }
        }
        return false;
    }
}
