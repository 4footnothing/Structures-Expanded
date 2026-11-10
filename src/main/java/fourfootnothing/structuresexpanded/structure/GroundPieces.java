package fourfootnothing.structuresexpanded.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructureLiquidSettings;
import net.minecraft.structure.StructurePiecesCollector;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.structure.pool.StructurePoolElement;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.intprovider.ConstantIntProvider;
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.structure.Structure;

import java.util.List;
import java.util.Optional;

// Pieces set on the ground around a structure (tents, cages, log piles around the illager camp). count clumps, each gap blocks out
// from the main outline in a random direction (pool weights apply); a clump's further pieces lie 1-2 blocks beside its first.
// ring: the clumps are spread evenly around at one shared gap. front: the side the templates' entrance is on; set, every piece turns it to the main outline.
// beside: next to a random piece of the earlier groups instead of the main outline (log piles by the tents).
// Every piece needs dry ground that varies at most max_height_variance under it and keeps SPACING blocks from the others.
// y_offset 0: the bottom layer replaces the top ground block; 1: the piece sits on the ground. Terrain adaptation meets that ground.
// If fewer than required (default: count's minimum) clumps fit, the whole structure is skipped.
public record GroundPieces(RegistryEntry<StructurePool> pool, IntProvider count, IntProvider clump, IntProvider gap, int yOffset, int maxHeightVariance,
                           boolean ring, Optional<Direction> front, boolean beside, Optional<Integer> required) {

    public static final Codec<GroundPieces> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            StructurePool.REGISTRY_CODEC.fieldOf("pool").forGetter(GroundPieces::pool),
            IntProvider.createValidatingCodec(0, 16).fieldOf("count").forGetter(GroundPieces::count),
            IntProvider.createValidatingCodec(1, 8).optionalFieldOf("clump", ConstantIntProvider.create(1)).forGetter(GroundPieces::clump),
            IntProvider.createValidatingCodec(0, 32).fieldOf("gap").forGetter(GroundPieces::gap),
            Codec.intRange(0, 1).optionalFieldOf("y_offset", 0).forGetter(GroundPieces::yOffset),
            Codec.intRange(0, 8).optionalFieldOf("max_height_variance", 2).forGetter(GroundPieces::maxHeightVariance),
            Codec.BOOL.optionalFieldOf("ring", false).forGetter(GroundPieces::ring),
            Direction.CODEC.optionalFieldOf("front").forGetter(GroundPieces::front),
            Codec.BOOL.optionalFieldOf("beside", false).forGetter(GroundPieces::beside),
            Codec.intRange(0, 16).optionalFieldOf("required").forGetter(GroundPieces::required)
    ).apply(instance, GroundPieces::new));

    private static final int TRIES = 12;  // spots tried per piece
    private static final int SPACING = 2; // free blocks kept between pieces
    private static final int STEP = 3;    // ground sampled every few blocks (plus the edges)

    // Adds the pieces around main (the placed structure's outline); taken holds every box already used and grows. False: too few fit.
    public boolean addTo(Structure.Context context, StructurePiecesCollector pieces, BlockBox main, List<BlockBox> taken) {
        Random random = context.random();
        int wanted = this.count.get(random), placed = 0, ringGap = this.gap.get(random);
        double base = random.nextDouble() * Math.PI * 2, step = Math.PI * 2 / Math.max(wanted, 1);
        List<BlockBox> earlier = List.copyOf(taken.subList(1, taken.size())); // taken[0] is the main outline
        for (int slot = 0; slot < wanted; slot++) {
            PoolStructurePiece first = null;
            for (int t = 0; t < TRIES && first == null; t++) {
                BlockBox around = this.beside && !earlier.isEmpty() ? earlier.get(random.nextInt(earlier.size())) : main;
                double angle = this.ring ? base + (slot + random.nextDouble() * 0.5 - 0.25) * step : random.nextDouble() * Math.PI * 2;
                first = tryPlace(context, around, angle, this.ring ? ringGap : this.gap.get(random), taken, random);
            }
            if (first == null) {
                continue;
            }
            add(first, pieces, taken);
            placed++;
            for (int i = 1, size = this.clump.get(random); i < size; i++) {
                for (int t = 0; t < TRIES; t++) {
                    PoolStructurePiece next = tryPlace(context, first.getBoundingBox(), random.nextDouble() * Math.PI * 2, 1 + random.nextInt(2), taken, random);
                    if (next != null) {
                        add(next, pieces, taken);
                        break;
                    }
                }
            }
        }
        return placed >= this.required.orElse(this.count.getMin());
    }

    private static void add(PoolStructurePiece piece, StructurePiecesCollector pieces, List<BlockBox> taken) {
        pieces.addPiece(piece);
        taken.add(piece.getBoundingBox());
    }

    // A random pool element gap blocks out from around in the angle's direction, or null if it would touch another piece or the ground isn't dry and flat.
    private PoolStructurePiece tryPlace(Structure.Context context, BlockBox around, double angle, int gap, List<BlockBox> taken, Random random) {
        StructureTemplateManager manager = context.structureTemplateManager();
        StructurePoolElement element = this.pool.value().getRandomElement(random);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        Direction inward = Direction.getFacing(-cos, 0, -sin);
        BlockRotation rotation = this.front.map(front -> facing(front, inward)).orElseGet(() -> BlockRotation.random(random));
        BlockBox size = element.getBoundingBox(manager, BlockPos.ORIGIN, rotation);
        double reach = FloatingPieces.toEdge(around, cos, sin) + FloatingPieces.toEdge(size, cos, sin) + gap;
        int dx = around.getCenter().getX() + (int) Math.round(cos * reach) - size.getCenter().getX();
        int dz = around.getCenter().getZ() + (int) Math.round(sin * reach) - size.getCenter().getZ();
        BlockBox footprint = size.offset(dx, 0, dz);
        for (BlockBox other : taken) {
            if (footprint.expand(SPACING).intersectsXZ(other.getMinX(), other.getMinZ(), other.getMaxX(), other.getMaxZ())) {
                return null; // checked before the ground: much cheaper
            }
        }
        Integer ground = ground(context, footprint);
        if (ground == null) {
            return null;
        }
        BlockPos pos = new BlockPos(dx, ground + this.yOffset - size.getMinY(), dz);
        // ground level delta: where terrain adaptation puts the ground top (just under a piece sitting on it, else its bottom layer)
        return new PoolStructurePiece(manager, element, pos, 1 - this.yOffset, rotation, element.getBoundingBox(manager, pos, rotation),
                StructureLiquidSettings.IGNORE_WATERLOGGING);
    }

    // The rotation that turns the template's front side to want.
    private static BlockRotation facing(Direction front, Direction want) {
        for (BlockRotation rotation : BlockRotation.values()) {
            if (rotation.rotate(front) == want) {
                return rotation;
            }
        }
        return BlockRotation.NONE; // front not horizontal
    }

    // Average top-block height under the footprint, or null if a sample is water or the ground varies too much.
    private Integer ground(Structure.Context context, BlockBox box) {
        ChunkGenerator generator = context.chunkGenerator();
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        long sum = 0, samples = 0;
        for (int x = box.getMinX(); ; x = Math.min(x + STEP, box.getMaxX())) {
            for (int z = box.getMinZ(); ; z = Math.min(z + STEP, box.getMaxZ())) {
                int surface = generator.getHeightInGround(x, z, Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig());
                int floor = generator.getHeightInGround(x, z, Heightmap.Type.OCEAN_FLOOR_WG, context.world(), context.noiseConfig());
                min = Math.min(min, surface);
                max = Math.max(max, surface);
                if (surface != floor || max - min > this.maxHeightVariance) {
                    return null;
                }
                sum += surface;
                samples++;
                if (z == box.getMaxZ()) {
                    break;
                }
            }
            if (x == box.getMaxX()) {
                break;
            }
        }
        return (int) Math.round(sum / (double) samples);
    }
}
