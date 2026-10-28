package fourfootnothing.structuresexpanded.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.StructureLiquidSettings;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.structure.pool.StructurePoolBasedGenerator;
import net.minecraft.structure.pool.alias.StructurePoolAliasBinding;
import net.minecraft.structure.pool.alias.StructurePoolAliasLookup;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.HeightContext;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.heightprovider.HeightProvider;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;
import net.minecraft.world.gen.structure.DimensionPadding;

import java.util.List;
import java.util.Optional;

public final class EnclosedDungeonStructure extends Structure {

    private final RegistryEntry<StructurePool> startPool;
    private final Optional<Identifier> startJigsawName;
    private final int size;
    private final HeightProvider startHeight;
    private final boolean useExpansionHack;
    private final Optional<Heightmap.Type> projectStartToHeightmap;
    private final int maxDistanceFromCenter;
    private final List<StructurePoolAliasBinding> poolAliasBindings;
    private final int footprintRadius;
    private final int dungeonHeight;

    public static final MapCodec<EnclosedDungeonStructure> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    configCodecBuilder(instance),
                    StructurePool.REGISTRY_CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
                    Identifier.CODEC.optionalFieldOf("start_jigsaw_name").forGetter(s -> s.startJigsawName),
                    Codec.intRange(0, 20).fieldOf("size").forGetter(s -> s.size),
                    HeightProvider.CODEC.fieldOf("start_height").forGetter(s -> s.startHeight),
                    Codec.BOOL.fieldOf("use_expansion_hack").forGetter(s -> s.useExpansionHack),
                    Heightmap.Type.CODEC.optionalFieldOf("project_start_to_heightmap").forGetter(s -> s.projectStartToHeightmap),
                    Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(s -> s.maxDistanceFromCenter),
                    Codec.list(StructurePoolAliasBinding.CODEC).optionalFieldOf("pool_aliases", List.of()).forGetter(s -> s.poolAliasBindings),
                    Codec.intRange(1, 64).fieldOf("footprint_radius").forGetter(s -> s.footprintRadius),
                    Codec.intRange(1, 128).fieldOf("dungeon_height").forGetter(s -> s.dungeonHeight)
            ).apply(instance, EnclosedDungeonStructure::new)
    );

    public EnclosedDungeonStructure(Structure.Config config, RegistryEntry<StructurePool> startPool,
                                    Optional<Identifier> startJigsawName, int size, HeightProvider startHeight,
                                    boolean useExpansionHack, Optional<Heightmap.Type> projectStartToHeightmap,
                                    int maxDistanceFromCenter, List<StructurePoolAliasBinding> poolAliasBindings,
                                    int footprintRadius, int dungeonHeight) {
        super(config);
        this.startPool = startPool;
        this.startJigsawName = startJigsawName;
        this.size = size;
        this.startHeight = startHeight;
        this.useExpansionHack = useExpansionHack;
        this.projectStartToHeightmap = projectStartToHeightmap;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.poolAliasBindings = poolAliasBindings;
        this.footprintRadius = footprintRadius;
        this.dungeonHeight = dungeonHeight;
    }

    @Override
    public Optional<StructurePosition> getStructurePosition(Structure.Context context) {
        ChunkPos chunkPos = context.chunkPos();
        int y = this.startHeight.get(context.random(), new HeightContext(context.chunkGenerator(), context.world()));
        BlockPos blockPos = new BlockPos(chunkPos.getStartX(), y, chunkPos.getStartZ());

        // Wrong biome: skip the costly enclosure check (the game rejects it at this spot anyway).
        if (!context.biomePredicate().test(context.biomeSource().getBiome(BiomeCoords.fromBlock(blockPos.getX()), BiomeCoords.fromBlock(y),
                BiomeCoords.fromBlock(blockPos.getZ()), context.noiseConfig().getMultiNoiseSampler()))
                || !isFullyEnclosed(context, blockPos)) {
            return Optional.empty();
        }

        return StructurePoolBasedGenerator.generate(
                context, this.startPool, this.startJigsawName, this.size, blockPos,
                this.useExpansionHack, this.projectStartToHeightmap, this.maxDistanceFromCenter,
                StructurePoolAliasLookup.create(this.poolAliasBindings, blockPos, context.seed()),
                DimensionPadding.NONE,
                StructureLiquidSettings.IGNORE_WATERLOGGING
        );
    }

    private boolean isFullyEnclosed(Structure.Context context, BlockPos origin) {
        int[][] checkOffsets = {
                {0, 0},
                {-footprintRadius, -footprintRadius},
                {footprintRadius, -footprintRadius},
                {-footprintRadius, footprintRadius},
                {footprintRadius, footprintRadius},
                {footprintRadius, 0},
                {-footprintRadius, 0},
                {0, footprintRadius},
                {0, -footprintRadius}
        };

        for (int[] offset : checkOffsets) {
            int x = origin.getX() + offset[0];
            int z = origin.getZ() + offset[1];

            VerticalBlockSample columnSample = context.chunkGenerator()
                    .getColumnSample(x, z, context.world(), context.noiseConfig());

            for (int y = origin.getY(); y <= origin.getY() + dungeonHeight; y++) {
                BlockState state = columnSample.getState(y);

                if (state.isAir()
                        || state.isOf(Blocks.WATER)
                        || state.isOf(Blocks.LAVA)
                        || state.isOf(Blocks.CAVE_AIR)) {
                    return false;
                }
            }
        }

        return true;
    }

    @Override
    public StructureType<?> getType() {
        return ModStructureTypes.ENCLOSED_DUNGEON;
    }
}