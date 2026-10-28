package fourfootnothing.structuresexpanded.mixin.world;

import net.minecraft.structure.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

// Read a template's blocks without placing it (TemplateTrees: tree templates for the trunk / foliage placers; IllagossaScouts: the scout airship).
@Mixin(StructureTemplate.class)
public interface StructureTemplateAccessor {
    @Accessor("blockInfoLists")
    List<StructureTemplate.PalettedBlockInfoList> structuresexpanded$getBlockInfoLists();

    @Accessor("entities")
    List<StructureTemplate.StructureEntityInfo> structuresexpanded$getEntities();
}
