package fourfootnothing.structuresexpanded.client.render;

import org.jetbrains.annotations.Nullable;

// Added to player render states: the coloured armour glint that player gets (Copper Cure / Negotiator), or null.
public interface CopperCureRenderState {
    @Nullable
    CopperGlint.Glint structuresexpanded$getGlint();

    void structuresexpanded$setGlint(@Nullable CopperGlint.Glint glint);
}
