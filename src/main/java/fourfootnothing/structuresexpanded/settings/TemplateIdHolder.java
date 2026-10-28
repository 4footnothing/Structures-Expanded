package fourfootnothing.structuresexpanded.settings;

import net.minecraft.util.Identifier;

// Lets a structure template remember which file it came from (set by StructureTemplateManagerMixin).
public interface TemplateIdHolder {
    Identifier structuresexpanded$getId();

    void structuresexpanded$setId(Identifier id);
}
