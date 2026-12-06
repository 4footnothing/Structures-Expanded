package fourfootnothing.structuresexpanded.structure;

import fourfootnothing.structuresexpanded.boss.RebuildContainersProcessor;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.structure.processor.StructureProcessorType;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.structure.StructureType;
import fourfootnothing.structuresexpanded.Structuresexpanded;

public class ModStructureTypes {

    public static StructureType<EnclosedDungeonStructure> ENCLOSED_DUNGEON;
    public static StructureType<FlatLandStructure> FLAT_LAND;
    public static StructureType<NetherFloorStructure> NETHER_FLOOR;
    public static StructureType<BalloonParadeStructure> BALLOON_PARADE;
    public static StructurePieceType LUSH_SURROUNDINGS_PIECE;
    public static StructureProcessorType<KeepFloraProcessor> KEEP_FLORA;
    public static StructureProcessorType<BirchLeavesProcessor> BIRCH_LEAVES;
    public static StructureProcessorType<RebuildContainersProcessor> REBUILD_CONTAINERS;

    public static void register() {
        LUSH_SURROUNDINGS_PIECE = Registry.register(Registries.STRUCTURE_PIECE, Identifier.of(Structuresexpanded.MOD_ID, "lush_surroundings"),
                (StructurePieceType.Simple) LushSurroundingsPiece::new);

        KEEP_FLORA = Registry.register(Registries.STRUCTURE_PROCESSOR, Identifier.of(Structuresexpanded.MOD_ID, "keep_flora"), () -> KeepFloraProcessor.CODEC);
        BIRCH_LEAVES = Registry.register(Registries.STRUCTURE_PROCESSOR, Identifier.of(Structuresexpanded.MOD_ID, "birch_leaves"), () -> BirchLeavesProcessor.CODEC);
        REBUILD_CONTAINERS = Registry.register(Registries.STRUCTURE_PROCESSOR, Identifier.of(Structuresexpanded.MOD_ID, "rebuild_containers"), () -> RebuildContainersProcessor.CODEC);

        ENCLOSED_DUNGEON = Registry.register(
                Registries.STRUCTURE_TYPE,
                Identifier.of(Structuresexpanded.MOD_ID, "enclosed_dungeon"),
                () -> EnclosedDungeonStructure.CODEC
        );

        FLAT_LAND = Registry.register(
                Registries.STRUCTURE_TYPE,
                Identifier.of(Structuresexpanded.MOD_ID, "flat_land"),
                () -> FlatLandStructure.CODEC
        );

        NETHER_FLOOR = Registry.register(Registries.STRUCTURE_TYPE, Identifier.of(Structuresexpanded.MOD_ID, "nether_floor"), () -> NetherFloorStructure.CODEC);

        BALLOON_PARADE = Registry.register(
                Registries.STRUCTURE_TYPE,
                Identifier.of(Structuresexpanded.MOD_ID, "balloon_parade"),
                () -> BalloonParadeStructure.CODEC
        );
    }
}