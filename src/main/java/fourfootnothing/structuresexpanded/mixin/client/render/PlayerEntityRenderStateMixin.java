package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.CopperCureRenderState;
import fourfootnothing.structuresexpanded.client.render.CopperGlint;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PlayerEntityRenderState.class)
public class PlayerEntityRenderStateMixin implements CopperCureRenderState {

    @Unique
    private CopperGlint.Glint structuresexpanded$glint;

    @Override
    public CopperGlint.Glint structuresexpanded$getGlint() {
        return structuresexpanded$glint;
    }

    @Override
    public void structuresexpanded$setGlint(CopperGlint.Glint glint) {
        structuresexpanded$glint = glint;
    }
}
