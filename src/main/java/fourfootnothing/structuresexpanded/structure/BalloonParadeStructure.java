package fourfootnothing.structuresexpanded.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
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
import net.minecraft.world.gen.HeightContext;
import net.minecraft.world.gen.heightprovider.HeightProvider;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// A close group of floating pool pieces (the balloon parade): count pieces (repeats allowed) within spread blocks of the chunk centre,
// each up to vertical blocks above/below start_height, never above another piece and at least clearance blocks above the ground.
public final class BalloonParadeStructure extends Structure {

    private static final int TRIES = 16;  // spots tried per piece, each a bit further out
    private static final int SPACING = 3; // free blocks kept between pieces

    private final RegistryEntry<StructurePool> pool;
    private final IntProvider count;
    private final HeightProvider startHeight;
    private final int spread;
    private final int vertical;
    private final int clearance;

    public static final MapCodec<BalloonParadeStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            configCodecBuilder(instance),
            StructurePool.REGISTRY_CODEC.fieldOf("pool").forGetter(s -> s.pool),
            IntProvider.createValidatingCodec(1, 32).fieldOf("count").forGetter(s -> s.count),
            HeightProvider.CODEC.fieldOf("start_height").forGetter(s -> s.startHeight),
            Codec.intRange(0, 64).fieldOf("spread").forGetter(s -> s.spread),
            Codec.intRange(0, 32).optionalFieldOf("vertical", 8).forGetter(s -> s.vertical),
            Codec.intRange(0, 64).optionalFieldOf("clearance", 12).forGetter(s -> s.clearance)
    ).apply(instance, BalloonParadeStructure::new));

    public BalloonParadeStructure(Structure.Config config, RegistryEntry<StructurePool> pool, IntProvider count, HeightProvider startHeight,
                                  int spread, int vertical, int clearance) {
        super(config);
        this.pool = pool;
        this.count = count;
        this.startHeight = startHeight;
        this.spread = spread;
        this.vertical = vertical;
        this.clearance = clearance;
    }

    @Override
    public Optional<StructurePosition> getStructurePosition(Structure.Context context) {
        Random random = context.random();
        BlockPos centre = new BlockPos(context.chunkPos().getCenterX(), this.startHeight.get(random, new HeightContext(context.chunkGenerator(), context.world())), context.chunkPos().getCenterZ());
        List<StructurePoolElement> elements = this.pool.value().getElementIndicesInRandomOrder(random).stream().distinct().toList();
        if (elements.isEmpty()) {
            return Optional.empty();
        }
        StructurePiecesCollector pieces = new StructurePiecesCollector();
        List<BlockBox> taken = new ArrayList<>();
        int wanted = this.count.get(random);
        for (int i = 0; i < wanted; i++) {
            StructurePoolElement element = elements.get(random.nextInt(elements.size()));
            for (int attempt = 0; attempt < TRIES; attempt++) {
                PoolStructurePiece piece = tryPlace(context, element, centre, this.spread + attempt * 2, taken, random);
                if (piece != null) {
                    pieces.addPiece(piece);
                    taken.add(piece.getBoundingBox());
                    break;
                }
            }
        }
        // too few fitted (mountains): no parade here rather than a lonely balloon
        return taken.size() < this.count.getMin() ? Optional.empty() : Optional.of(new StructurePosition(centre, Either.right(pieces)));
    }

    // One random spot within reach of the centre, or null if it overlaps (seen from above) another piece or is too close to the ground.
    private PoolStructurePiece tryPlace(Structure.Context context, StructurePoolElement element, BlockPos centre, int reach, List<BlockBox> taken, Random random) {
        StructureTemplateManager manager = context.structureTemplateManager();
        BlockRotation rotation = BlockRotation.random(random);
        BlockBox size = element.getBoundingBox(manager, BlockPos.ORIGIN, rotation);
        int x = centre.getX() + random.nextBetween(-reach, reach) - size.getCenter().getX();
        int z = centre.getZ() + random.nextBetween(-reach, reach) - size.getCenter().getZ();
        int y = centre.getY() + random.nextBetween(-this.vertical, this.vertical) - size.getMinY();
        BlockBox box = element.getBoundingBox(manager, new BlockPos(x, y, z), rotation);
        if (box.getMaxY() > context.world().getTopYInclusive()) {
            return null;
        }
        BlockBox spaced = box.expand(SPACING);
        for (BlockBox other : taken) {
            if (spaced.intersectsXZ(other.getMinX(), other.getMinZ(), other.getMaxX(), other.getMaxZ())) {
                return null;
            }
        }
        int[][] columns = {{box.getMinX(), box.getMinZ()}, {box.getMaxX(), box.getMinZ()}, {box.getMinX(), box.getMaxZ()},
                {box.getMaxX(), box.getMaxZ()}, {box.getCenter().getX(), box.getCenter().getZ()}};
        for (int[] column : columns) {
            if (context.chunkGenerator().getHeightInGround(column[0], column[1], Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig()) + this.clearance > box.getMinY()) {
                return null; // a mountain in the way
            }
        }
        return new PoolStructurePiece(manager, element, new BlockPos(x, y, z), 0, rotation, box, StructureLiquidSettings.IGNORE_WATERLOGGING);
    }

    @Override
    public StructureType<?> getType() {
        return ModStructureTypes.BALLOON_PARADE;
    }
}
