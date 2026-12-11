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
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.List;

// The creeks (Creeks, biome creek), in two goes. cut(): right after a chunk's surface is laid (NoiseChunkGeneratorMixin), before any chunk round
// it grows plants or trees into it, every column on or by a creek is cut: water 1-2 deep up to sea level (y 62) on a bed of mud, clay, gravel,
// sand and dirt, then banks climbing back up to the ground (1 block a block for 2 blocks, then 0.7, or straight up to high land within
// SHORE + VALLEY: steep sides like a river's, closing round a creek's dry head too); mud on the low banks in patches. The look follows the
// ground it runs through (Ground): sand all through in deserts and on beaches, stone and gravel (no mud) on stony shores and the stony
// flats. generate() (raw generation, every overworld chunk, ModFeatures), once caves are carved: caves beside or under the water are plugged
// with dirt, then, as rivers have them: sea grass, lily pads over soft beds, sugar cane on dirt / sand banks at the water's level, sword
// grass (short grass without Custom Plants) on grass along the water. A plain creek (Creeks.Hit) is a small vanilla river: a bed of sand,
// gravel, clay and dirt, no mud, lily pads or sugar cane. Only where the ground stands over the water; never in or by a structure. The _WG
// heightmaps are brought up to date, the later features place by them.
public class CreekFeature extends Feature<DefaultFeatureConfig> {

    private static final int STRUCTURE_GAP = 3, NONE = Integer.MIN_VALUE;
    private static final double STEEP = 2, SLOPE = 0.7; // the banks' first blocks rise 1 a block, then SLOPE a block
    private static final double SHORE = 1, VALLEY = 12; // higher land: its sides climb straight to it from SHORE past the water, by VALLEY blocks further
    private static final SimplexNoiseSampler NOISE = new SimplexNoiseSampler(new CheckedRandom(0xBEDL));
    private static final Block[] BED = {Blocks.MUD, Blocks.CLAY, Blocks.GRAVEL, Blocks.SAND, Blocks.DIRT}, PLAIN_BED = {Blocks.CLAY, Blocks.GRAVEL, Blocks.SAND, Blocks.SAND, Blocks.DIRT},
            ROCK_BED = {Blocks.STONE, Blocks.GRAVEL, Blocks.GRAVEL, Blocks.GRAVEL, Blocks.ANDESITE};

    // The ground the creek runs through (the column's surface as laid, before any feature): it takes that look.
    private enum Ground {
        GRASS, // grass / dirt: the beds above, mud in patches
        SAND,  // deserts, beaches: sand all through
        ROCK   // stony shores, gravel, the stony flats: stone and gravel, no mud, grass or sugar cane
    }

    public CreekFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    public static void cut(ChunkRegion region, Chunk chunk, NoiseConfig noiseConfig) {
        ChunkPos cp = chunk.getPos();
        Creeks.Land land = land(noiseConfig);
        List<BlockBox> structures = null; // looked up once a column needs cutting (most chunks have no creek)
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int i = 0; i < 256; i++) {
            int x = cp.getStartX() + (i >> 4), z = cp.getStartZ() + (i & 15);
            Creeks.Hit hit = Creeks.find(land, x, z);
            double distance = hit.distance(), wet = wet(hit);
            int top = region.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z) - 1;
            int cut = cut(distance - wet, top);
            if (distance >= Creeks.REACH || top < Creeks.WATER_TOP || distance >= wet && cut >= top) { // ground at y 62 is dry: cut it, or it walls the creek off
                continue;
            }
            if (structures == null) {
                structures = StructureClearance.pieceBoxes(region, cp);
            }
            if (nearStructure(structures, x, z, top)) {
                continue;
            }
            BlockState surface = region.getBlockState(pos.set(x, top, z));
            Ground ground = surface.isIn(BlockTags.SAND) || surface.isOf(Blocks.SANDSTONE) ? Ground.SAND
                    : surface.isIn(BlockTags.DIRT) && !land.flats(x, z) ? Ground.GRASS : Ground.ROCK;
            if (distance < wet) { // water: 2 deep in the middle half, 1 at the sides
                int bed = bed(distance, wet);
                for (int y = top; y > bed; y--) {
                    region.setBlockState(pos.setY(y), (y > Creeks.WATER_TOP ? Blocks.AIR : Blocks.WATER).getDefaultState(), 2);
                }
                double kind = 0.5 + 0.5 * NOISE.sample(x / 7.0, z / 7.0);
                Block[] beds = ground == Ground.ROCK ? ROCK_BED : hit.plain() ? PLAIN_BED : BED;
                region.setBlockState(pos.setY(bed), ground == Ground.SAND ? sand(surface) : beds[Math.min(beds.length - 1, (int) (kind * beds.length))].getDefaultState(), 2);
            } else { // bank: the ground stepped down towards the water, its own top block kept (mud in patches low down by grass)
                for (int y = top; y > cut; y--) {
                    region.setBlockState(pos.setY(y), Blocks.AIR.getDefaultState(), 2);
                }
                boolean mud = ground == Ground.GRASS && !hit.plain() && cut <= Creeks.WATER_TOP + 1 && NOISE.sample(x / 9.0 + 40.5, z / 9.0) > 0.25;
                region.setBlockState(pos.setY(cut), mud ? Blocks.MUD.getDefaultState() : ground == Ground.SAND ? sand(surface)
                        : ground == Ground.ROCK && surface.isIn(BlockTags.DIRT) ? Blocks.STONE.getDefaultState() : surface, 2); // the flats' grass: rock
            }
            for (Heightmap.Type type : new Heightmap.Type[] {Heightmap.Type.WORLD_SURFACE_WG, Heightmap.Type.OCEAN_FLOOR_WG}) {
                chunk.getHeightmap(type).trackUpdate(x & 15, top, z & 15, region.getBlockState(pos.set(x, top, z)));
            }
        }
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos chunk = new ChunkPos(context.getOrigin());
        Creeks.Land land = land(world.toServerWorld().getChunkManager().getNoiseConfig());
        List<BlockBox> structures = null;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int[] bed = new int[256], bank = new int[256]; // per column: the water's bed, or the bank's top (NONE: no creek)
        boolean[] plain = new boolean[256];
        boolean any = false;
        for (int i = 0; i < 256; i++) {
            int x = chunk.getStartX() + (i >> 4), z = chunk.getStartZ() + (i & 15);
            bed[i] = bank[i] = NONE;
            Creeks.Hit hit = Creeks.find(land, x, z);
            double distance = hit.distance(), wet = wet(hit);
            plain[i] = hit.plain();
            if (distance >= Creeks.REACH) {
                continue;
            }
            if (structures == null) {
                structures = world instanceof ChunkRegion region ? StructureClearance.pieceBoxes(region, chunk) : List.of();
            }
            int top = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, x, z) - 1;
            if (nearStructure(structures, x, z, top)) {
                continue;
            }
            if (distance >= wet) {
                bank[i] = top;
                continue;
            }
            int b = bed(distance, wet);
            if (!world.getBlockState(pos.set(x, b + 1, z)).isOf(Blocks.WATER) || world.getBlockState(pos.setY(b)).isOf(Blocks.WATER)) {
                continue; // not cut (low ground, a lake): leave it
            }
            bed[i] = b;
            any = true;
            for (Direction side : Direction.Type.HORIZONTAL) { // a cave beside or under the water would drain it
                for (int y = b + 1; y <= Creeks.WATER_TOP; y++) {
                    if (world.isAir(pos.set(x, y, z).move(side))) {
                        world.setBlockState(pos, Blocks.DIRT.getDefaultState(), 2);
                    }
                }
            }
            if (world.isAir(pos.set(x, b - 1, z))) {
                world.setBlockState(pos, Blocks.DIRT.getDefaultState(), 2);
            }
        }
        if (any) {
            plant(world, chunk, bed, bank, plain, context.getRandom(), world.toServerWorld().getGameRules().getBoolean(StructureSettings.CUSTOM_PLANTS));
        }
        return any;
    }

    private static Creeks.Land land(NoiseConfig config) {
        MultiNoiseUtil.MultiNoiseSampler noise = config.getMultiNoiseSampler();
        return new Creeks.Land(ModBiomes.seed(), noise.depth(), noise.temperature(), noise.humidity(), noise.continentalness(), noise.erosion(), noise.weirdness());
    }

    private static double wet(Creeks.Hit hit) {
        return hit.halfWidth() >= 0.5 ? hit.halfWidth() : 0; // a dry head has no water, but the valley still closes round it
    }

    private static int bed(double distance, double wet) {
        return Creeks.WATER_TOP - (distance < wet / 2 ? 2 : 1);
    }

    // The bank's top this many blocks past the water: the bank slope, or a straight climb to the column's own ground SHORE + VALLEY out if
    // that's steeper (high land gets steep sides, as vanilla's rivers cut through hills, not a wide gentle funnel).
    private static int cut(double past, int top) {
        double rise = past <= STEEP ? past : STEEP + (past - STEEP) * SLOPE;
        return Creeks.WATER_TOP + (int) Math.max(rise, (top - Creeks.WATER_TOP) * Math.max(0, past - SHORE) / VALLEY);
    }

    // A desert's or beach's own sand (red sand stays red).
    private static BlockState sand(BlockState surface) {
        return surface.isIn(BlockTags.SAND) ? surface : Blocks.SAND.getDefaultState();
    }

    private static void plant(StructureWorldAccess world, ChunkPos chunk, int[] bed, int[] bank, boolean[] plain, Random random, boolean customPlants) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int i = 0; i < 256; i++) {
            int x = chunk.getStartX() + (i >> 4), z = chunk.getStartZ() + (i & 15);
            float roll = random.nextFloat();
            if (bed[i] != NONE) {
                boolean deep = bed[i] < Creeks.WATER_TOP - 1;
                if (roll < 0.08F && !plain[i] && soft(world.getBlockState(pos.set(x, bed[i], z)))) { // over mud, clay, dirt: not rock or sand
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

    private static boolean soft(BlockState bed) {
        return bed.isOf(Blocks.MUD) || bed.isOf(Blocks.CLAY) || bed.isOf(Blocks.DIRT);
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
