package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.settings.StructureEntityFilter;
import fourfootnothing.structuresexpanded.settings.TemplateIdHolder;
import fourfootnothing.structuresexpanded.structure.StructureEntityFixes;
import fourfootnothing.structuresexpanded.structure.StructureResidents;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.ErrorReporter;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ServerWorldAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

// Our structure templates spawn their saved entities (plus tent residents) through the world's Structures Expanded Settings,
// then made persistent with block leashes moved to the placement (NBT files unchanged).
@Mixin(StructureTemplate.class)
public class StructureTemplateMixin implements TemplateIdHolder {

    @Shadow
    @Final
    private List<StructureTemplate.StructureEntityInfo> entities;

    @Shadow
    @Final
    private List<StructureTemplate.PalettedBlockInfoList> blockInfoLists;

    @Unique
    private Identifier structuresexpanded$id;

    @Override
    public Identifier structuresexpanded$getId() {
        return structuresexpanded$id;
    }

    @Override
    public void structuresexpanded$setId(Identifier id) {
        structuresexpanded$id = id;
    }

    @Redirect(method = "spawnEntities", at = @At(value = "FIELD", target = "Lnet/minecraft/structure/StructureTemplate;entities:Ljava/util/List;", opcode = 180)) // 180 = GETFIELD
    private List<StructureTemplate.StructureEntityInfo> structuresexpanded$filterEntities(StructureTemplate template, ServerWorldAccess world, BlockPos pos,
            BlockMirror mirror, BlockRotation rotation, BlockPos pivot, BlockBox area, boolean initializeMobs, ErrorReporter reporter) {
        if (structuresexpanded$id == null || !structuresexpanded$id.getNamespace().equals(Structuresexpanded.MOD_ID)) {
            return entities;
        }
        List<StructureTemplate.StructureEntityInfo> all = StructureResidents.add(entities, structuresexpanded$id, blockInfoLists, world, pos);
        return StructureEntityFixes.fix(StructureEntityFilter.filter(all, structuresexpanded$id, world, pos), structuresexpanded$id, pos, mirror, rotation, pivot);
    }
}
