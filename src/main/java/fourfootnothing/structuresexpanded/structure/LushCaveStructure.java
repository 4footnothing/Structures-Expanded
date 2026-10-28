package fourfootnothing.structuresexpanded.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.mixin.world.StructureTemplateAccessor;
import net.minecraft.structure.StructurePiecesCollector;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

// One template set in its own lush cavern (LushCavernPiece) deep enough that min_rock_above blocks of rock stay over the cavern.
// The floor is the lowest height (from min_floor up, every 4) where the structure's biomes (lush caves) are found both at the
// floor and halfway up the house. The template's bottom layer is its ground; its air is left out (TemplatePiece).
public final class LushCaveStructure extends Structure {

    private static final int FLOOR_STEP = 4;

    private final Identifier template;
    private final int minFloor;
    private final int minRockAbove;

    public static final MapCodec<LushCaveStructure> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    configCodecBuilder(instance),
                    Identifier.CODEC.fieldOf("template").forGetter(s -> s.template),
                    Codec.intRange(-64, 256).optionalFieldOf("min_floor", -40).forGetter(s -> s.minFloor),
                    Codec.intRange(0, 64).optionalFieldOf("min_rock_above", 8).forGetter(s -> s.minRockAbove)
            ).apply(instance, LushCaveStructure::new)
    );

    public LushCaveStructure(Structure.Config config, Identifier template, int minFloor, int minRockAbove) {
        super(config);
        this.template = template;
        this.minFloor = minFloor;
        this.minRockAbove = minRockAbove;
    }

    @Override
    public Optional<StructurePosition> getStructurePosition(Structure.Context context) {
        ChunkPos chunkPos = context.chunkPos();
        BlockRotation rotation = BlockRotation.random(context.random());
        StructureTemplate house = context.structureTemplateManager().getTemplateOrBlank(this.template);
        StructurePlacementData placement = TemplatePiece.placement(rotation);
        BlockPos layoutPos = new BlockPos(chunkPos.getStartX(), 0, chunkPos.getStartZ());
        BlockBox houseBox = house.calculateBoundingBox(placement, layoutPos);
        BlockBox area = LushCavernPiece.box(houseBox, 0, new int[]{houseBox.getBlockCountY() - 1});
        int[] tops = tops(house, placement, layoutPos, area);
        int maxTop = Arrays.stream(tops).max().orElse(0);
        int centreX = houseBox.getCenter().getX(), centreZ = houseBox.getCenter().getZ();
        int roof = Integer.MAX_VALUE; // lowest ground (or sea floor) over the cavern
        for (int[] corner : new int[][]{{area.getMinX(), area.getMinZ()}, {area.getMaxX(), area.getMinZ()}, {area.getMinX(), area.getMaxZ()},
                {area.getMaxX(), area.getMaxZ()}, {centreX, centreZ}}) {
            roof = Math.min(roof, context.chunkGenerator().getHeightInGround(corner[0], corner[1], Heightmap.Type.OCEAN_FLOOR_WG, context.world(), context.noiseConfig()));
        }
        for (int floor = this.minFloor; floor + maxTop + LushCavernPiece.HEADROOM + this.minRockAbove <= roof; floor += FLOOR_STEP) {
            BlockPos at = new BlockPos(centreX, floor + 2, centreZ);
            if (lush(context, at) && lush(context, at.up(maxTop / 2))) {
                StructurePiecesCollector pieces = new StructurePiecesCollector();
                pieces.addPiece(new LushCavernPiece(houseBox.offset(0, floor, 0), floor, tops, context.seed() ^ chunkPos.toLong()));
                pieces.addPiece(new TemplatePiece(context.structureTemplateManager(), this.template, layoutPos.up(floor), rotation));
                return Optional.of(new StructurePosition(at, Either.right(pieces))); // vanilla checks the biome here too
            }
        }
        return Optional.empty();
    }

    private static boolean lush(Structure.Context context, BlockPos pos) {
        return context.biomePredicate().test(context.biomeSource().getBiome(BiomeCoords.fromBlock(pos.getX()), BiomeCoords.fromBlock(pos.getY()),
                BiomeCoords.fromBlock(pos.getZ()), context.noiseConfig().getMultiNoiseSampler()));
    }

    // The template's highest non-air block per column of `area` (rotated, y above its bottom layer), -1 where it has none.
    private static int[] tops(StructureTemplate house, StructurePlacementData placement, BlockPos layoutPos, BlockBox area) {
        int[] tops = new int[area.getBlockCountX() * area.getBlockCountZ()];
        Arrays.fill(tops, -1);
        List<StructureTemplate.PalettedBlockInfoList> lists = ((StructureTemplateAccessor) house).structuresexpanded$getBlockInfoLists();
        if (lists.isEmpty()) {
            return tops;
        }
        for (StructureTemplate.StructureBlockInfo info : lists.getFirst().getAll()) {
            if (info.state().isAir()) {
                continue;
            }
            BlockPos pos = StructureTemplate.transform(placement, info.pos()).add(layoutPos);
            int index = (pos.getX() - area.getMinX()) * area.getBlockCountZ() + (pos.getZ() - area.getMinZ());
            tops[index] = Math.max(tops[index], pos.getY() - layoutPos.getY());
        }
        return tops;
    }

    @Override
    public StructureType<?> getType() {
        return ModStructureTypes.LUSH_CAVE;
    }
}
