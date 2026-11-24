package fourfootnothing.structuresexpanded.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.StructureLiquidSettings;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructurePiecesCollector;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.structure.pool.StructurePoolBasedGenerator;
import net.minecraft.structure.pool.alias.StructurePoolAliasBinding;
import net.minecraft.structure.pool.alias.StructurePoolAliasLookup;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.structure.DimensionPadding;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.List;
import java.util.Optional;

// A jigsaw structure laid out like vanilla's (start on the surface, pieces following the ground, use_expansion_hack) that never stands
// in water: once laid out, every piece's corners and middle must be dry land (no water on top), or the spot isn't used. For the villager
// city: vanilla's village pools, deeper and wider, with pool_aliases swapping in its own houses pools.
public final class DryJigsawStructure extends Structure {

    public static final MapCodec<DryJigsawStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            configCodecBuilder(instance),
            StructurePool.REGISTRY_CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
            Codec.intRange(0, 20).fieldOf("size").forGetter(s -> s.size),
            Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(s -> s.maxDistanceFromCenter),
            Codec.list(StructurePoolAliasBinding.CODEC).optionalFieldOf("pool_aliases", List.of()).forGetter(s -> s.poolAliasBindings)
    ).apply(instance, DryJigsawStructure::new));

    private static final int GRID = 28; // the quick water check's spacing, over max_distance_from_center round the start
    private final RegistryEntry<StructurePool> startPool;
    private final int size, maxDistanceFromCenter;
    private final List<StructurePoolAliasBinding> poolAliasBindings;

    public DryJigsawStructure(Structure.Config config, RegistryEntry<StructurePool> startPool, int size, int maxDistanceFromCenter,
                              List<StructurePoolAliasBinding> poolAliasBindings) {
        super(config);
        this.startPool = startPool;
        this.size = size;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.poolAliasBindings = poolAliasBindings;
    }

    @Override
    public Optional<StructurePosition> getStructurePosition(Structure.Context context) {
        BlockPos start = new BlockPos(context.chunkPos().getStartX(), 0, context.chunkPos().getStartZ());
        int y = context.chunkGenerator().getHeightInGround(start.getX(), start.getZ(), Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig());
        if (!context.biomePredicate().test(context.biomeSource().getBiome(BiomeCoords.fromBlock(start.getX()), BiomeCoords.fromBlock(y),
                BiomeCoords.fromBlock(start.getZ()), context.noiseConfig().getMultiNoiseSampler()))) {
            return Optional.empty(); // before the layout and the water check
        }
        for (int dx = -this.maxDistanceFromCenter; dx <= this.maxDistanceFromCenter; dx += GRID) { // a quick look for water first: laying a city out is slow
            for (int dz = -this.maxDistanceFromCenter; dz <= this.maxDistanceFromCenter; dz += GRID) {
                if (FlatLandStructure.wet(context, start.getX() + dx, start.getZ() + dz)) {
                    return Optional.empty();
                }
            }
        }
        Optional<StructurePosition> layout = StructurePoolBasedGenerator.generate(context, this.startPool, Optional.empty(), this.size, start, true,
                Optional.of(Heightmap.Type.WORLD_SURFACE_WG), this.maxDistanceFromCenter, StructurePoolAliasLookup.create(this.poolAliasBindings, start, context.seed()),
                DimensionPadding.NONE, StructureLiquidSettings.APPLY_WATERLOGGING);
        if (layout.isEmpty()) {
            return Optional.empty();
        }
        StructurePiecesCollector pieces = layout.get().generate();
        for (StructurePiece piece : pieces.toList().pieces()) {
            BlockBox box = piece.getBoundingBox();
            int[][] points = {{box.getMinX(), box.getMinZ()}, {box.getMaxX(), box.getMinZ()}, {box.getMinX(), box.getMaxZ()}, {box.getMaxX(), box.getMaxZ()},
                    {box.getCenter().getX(), box.getCenter().getZ()}};
            for (int[] point : points) {
                if (FlatLandStructure.wet(context, point[0], point[1])) {
                    return Optional.empty();
                }
            }
        }
        return Optional.of(new StructurePosition(layout.get().position(), Either.right(pieces)));
    }

    @Override
    public StructureType<?> getType() {
        return ModStructureTypes.DRY_JIGSAW;
    }
}
