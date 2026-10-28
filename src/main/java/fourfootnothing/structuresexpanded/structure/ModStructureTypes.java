package fourfootnothing.structuresexpanded.structure;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.structure.StructureType;
import fourfootnothing.structuresexpanded.Structuresexpanded;

public class ModStructureTypes {

    public static StructureType<EnclosedDungeonStructure> ENCLOSED_DUNGEON;
    public static StructureType<FlatLandStructure> FLAT_LAND;
    public static StructureType<BalloonParadeStructure> BALLOON_PARADE;
    public static StructureType<LushCaveStructure> LUSH_CAVE;
    public static StructurePieceType TEMPLATE_PIECE;
    public static StructurePieceType LUSH_CAVERN_PIECE;

    public static void register() {
        LUSH_CAVE = Registry.register(Registries.STRUCTURE_TYPE, Identifier.of(Structuresexpanded.MOD_ID, "lush_cave"), () -> LushCaveStructure.CODEC);
        TEMPLATE_PIECE = Registry.register(Registries.STRUCTURE_PIECE, Identifier.of(Structuresexpanded.MOD_ID, "template"),
                (StructurePieceType.ManagerAware) TemplatePiece::new);
        LUSH_CAVERN_PIECE = Registry.register(Registries.STRUCTURE_PIECE, Identifier.of(Structuresexpanded.MOD_ID, "lush_cavern"),
                (StructurePieceType.Simple) LushCavernPiece::new);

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

        BALLOON_PARADE = Registry.register(
                Registries.STRUCTURE_TYPE,
                Identifier.of(Structuresexpanded.MOD_ID, "balloon_parade"),
                () -> BalloonParadeStructure.CODEC
        );
    }
}