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
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayList;
import java.util.List;

// Pieces floating in the air around a structure (hot air balloons around the dock tower). count different elements of the pool
// (never the same one twice), each gap blocks out from the main outline in a random direction, its bottom height blocks above the
// structure's bottom and at least clearance blocks above the ground below it.
public record FloatingPieces(RegistryEntry<StructurePool> pool, IntProvider count, IntProvider gap, IntProvider height, int clearance) {

    public static final Codec<FloatingPieces> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            StructurePool.REGISTRY_CODEC.fieldOf("pool").forGetter(FloatingPieces::pool),
            IntProvider.createValidatingCodec(0, 8).fieldOf("count").forGetter(FloatingPieces::count),
            IntProvider.createValidatingCodec(0, 32).fieldOf("gap").forGetter(FloatingPieces::gap),
            IntProvider.createValidatingCodec(0, 128).fieldOf("height").forGetter(FloatingPieces::height),
            Codec.intRange(0, 32).optionalFieldOf("clearance", 4).forGetter(FloatingPieces::clearance)
    ).apply(instance, FloatingPieces::new));

    private static final int TRIES = 8;   // spots tried per piece
    private static final int SPACING = 2; // free blocks kept between pieces

    // Adds the floating pieces to an already placed (shifted) structure.
    public void addTo(Structure.Context context, StructurePiecesCollector pieces) {
        Random random = context.random();
        BlockBox main = pieces.getBoundingBox();
        List<BlockBox> taken = new ArrayList<>(List.of(main));
        List<StructurePoolElement> elements = this.pool.value().getElementIndicesInRandomOrder(random).stream().distinct().toList();
        int wanted = this.count.get(random);
        int placed = 0;
        for (StructurePoolElement element : elements) {
            if (placed == wanted) {
                break;
            }
            for (int i = 0; i < TRIES; i++) {
                PoolStructurePiece piece = tryPlace(context, element, main, taken, random);
                if (piece != null) {
                    pieces.addPiece(piece);
                    taken.add(piece.getBoundingBox());
                    placed++;
                    break;
                }
            }
        }
    }

    // One random spot around the main outline, or null if it would touch another piece, sit too close to the ground or float above the structure.
    private PoolStructurePiece tryPlace(Structure.Context context, StructurePoolElement element, BlockBox main, List<BlockBox> taken, Random random) {
        StructureTemplateManager manager = context.structureTemplateManager();
        BlockRotation rotation = BlockRotation.random(random);
        BlockBox size = element.getBoundingBox(manager, BlockPos.ORIGIN, rotation);
        double angle = random.nextDouble() * Math.PI * 2, cos = Math.cos(angle), sin = Math.sin(angle);
        double reach = toEdge(main, cos, sin) + toEdge(size, cos, sin) + this.gap.get(random);
        int dx = main.getCenter().getX() + (int) Math.round(cos * reach) - size.getCenter().getX();
        int dz = main.getCenter().getZ() + (int) Math.round(sin * reach) - size.getCenter().getZ();
        int ground = Integer.MIN_VALUE;
        for (int x = size.getMinX() + dx; ; x = Math.min(x + 4, size.getMaxX() + dx)) {
            for (int z = size.getMinZ() + dz; ; z = Math.min(z + 4, size.getMaxZ() + dz)) {
                ground = Math.max(ground, context.chunkGenerator().getHeightInGround(x, z, Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig()));
                if (z == size.getMaxZ() + dz) {
                    break;
                }
            }
            if (x == size.getMaxX() + dx) {
                break;
            }
        }
        int y = Math.max(main.getMinY() + this.height.get(random), ground + this.clearance);
        if (y > main.getMaxY() || y + size.getBlockCountY() > context.world().getTopYInclusive()) {
            return null;
        }
        BlockPos pos = new BlockPos(dx, y - size.getMinY(), dz);
        BlockBox box = element.getBoundingBox(manager, pos, rotation);
        for (BlockBox other : taken) {
            if (box.expand(SPACING).intersects(other)) {
                return null;
            }
        }
        return new PoolStructurePiece(manager, element, pos, 0, rotation, box, StructureLiquidSettings.IGNORE_WATERLOGGING);
    }

    // Distance from a box's centre to its edge along a direction.
    static double toEdge(BlockBox box, double cos, double sin) {
        return Math.min(box.getBlockCountX() / 2.0 / Math.max(Math.abs(cos), 1e-6), box.getBlockCountZ() / 2.0 / Math.max(Math.abs(sin), 1e-6));
    }
}
