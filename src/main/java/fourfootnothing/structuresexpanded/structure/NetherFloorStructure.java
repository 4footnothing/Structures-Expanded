package fourfootnothing.structuresexpanded.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.mixin.world.PoolStructurePieceAccessor;
import net.minecraft.block.BlockState;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructureLiquidSettings;
import net.minecraft.structure.StructurePiecesCollector;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.structure.pool.StructurePoolBasedGenerator;
import net.minecraft.structure.pool.alias.StructurePoolAliasLookup;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.structure.DimensionPadding;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.List;
import java.util.Optional;

// A jigsaw structure stood on a cave floor (the Nether has no usable heightmap): under its middle, the lowest floor between min_y and
// max_y with at least min_clearance air blocks over it, and no lava under its corners. Whatever rock is still in its way is carved by
// the structure's terrain_adaptation (beard_box), so a tall structure fits a cavern as far as the cavern goes.
public final class NetherFloorStructure extends Structure {

    private final RegistryEntry<StructurePool> startPool;
    private final int size, maxDistanceFromCenter, minY, maxY, minClearance;

    public static final MapCodec<NetherFloorStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            configCodecBuilder(instance),
            StructurePool.REGISTRY_CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
            Codec.intRange(0, 20).fieldOf("size").forGetter(s -> s.size),
            Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(s -> s.maxDistanceFromCenter),
            Codec.INT.fieldOf("min_y").forGetter(s -> s.minY),
            Codec.INT.fieldOf("max_y").forGetter(s -> s.maxY),
            Codec.intRange(1, 128).fieldOf("min_clearance").forGetter(s -> s.minClearance)
    ).apply(instance, NetherFloorStructure::new));

    public NetherFloorStructure(Structure.Config config, RegistryEntry<StructurePool> startPool, int size, int maxDistanceFromCenter, int minY, int maxY, int minClearance) {
        super(config);
        this.startPool = startPool;
        this.size = size;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.minY = minY;
        this.maxY = maxY;
        this.minClearance = minClearance;
    }

    @Override
    public Optional<StructurePosition> getStructurePosition(Structure.Context context) {
        BlockPos layoutPos = new BlockPos(context.chunkPos().getStartX(), 0, context.chunkPos().getStartZ());
        if (!context.biomePredicate().test(context.biomeSource().getBiome(BiomeCoords.fromBlock(layoutPos.getX()), BiomeCoords.fromBlock(minY),
                BiomeCoords.fromBlock(layoutPos.getZ()), context.noiseConfig().getMultiNoiseSampler()))) {
            return Optional.empty(); // before the layout and the column samples
        }
        Optional<StructurePosition> layout = StructurePoolBasedGenerator.generate(context, startPool, Optional.empty(), size, layoutPos, false, Optional.empty(),
                maxDistanceFromCenter, StructurePoolAliasLookup.create(List.of(), layoutPos, context.seed()), DimensionPadding.NONE, StructureLiquidSettings.IGNORE_WATERLOGGING);
        if (layout.isEmpty()) {
            return Optional.empty();
        }
        StructurePiecesCollector pieces = layout.get().generate();
        BlockBox box = pieces.getBoundingBox();
        VerticalBlockSample middle = column(context, box.getCenter().getX(), box.getCenter().getZ());
        List<VerticalBlockSample> corners = List.of(column(context, box.getMinX(), box.getMinZ()), column(context, box.getMaxX(), box.getMinZ()),
                column(context, box.getMinX(), box.getMaxZ()), column(context, box.getMaxX(), box.getMaxZ()));
        for (int y = minY; y <= maxY; y++) {
            int floor = y;
            if (!ground(middle.getState(y - 1)) || clearance(middle, y) < minClearance || corners.stream().anyMatch(corner -> !corner.getState(floor - 1).getFluidState().isEmpty())) {
                continue;
            }
            pieces.shift(y);
            pieces.toList().pieces().forEach(piece -> { // vanilla's delta 1 pulls the rock up level with the bottom layer, sinking it a block
                if (piece instanceof PoolStructurePiece pool) {
                    ((PoolStructurePieceAccessor) pool).structuresexpanded$setGroundLevelDelta(0);
                }
            });
            return Optional.of(new StructurePosition(layoutPos.up(y), Either.right(pieces)));
        }
        return Optional.empty();
    }

    private static VerticalBlockSample column(Structure.Context context, int x, int z) {
        return context.chunkGenerator().getColumnSample(x, z, context.world(), context.noiseConfig());
    }

    private static boolean ground(BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty();
    }

    // Air blocks from y up (counted to min_clearance).
    private int clearance(VerticalBlockSample column, int y) {
        int air = 0;
        while (air < minClearance && column.getState(y + air).isAir()) {
            air++;
        }
        return air;
    }

    @Override
    public StructureType<?> getType() {
        return ModStructureTypes.NETHER_FLOOR;
    }
}
