package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.GoldenArrowState;
import net.minecraft.client.render.entity.state.ArrowEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ArrowEntityRenderState.class)
public class ArrowEntityRenderStateMixin implements GoldenArrowState {

    @Unique
    private boolean structuresexpanded$golden;

    @Override
    public boolean structuresexpanded$isGolden() {
        return structuresexpanded$golden;
    }

    @Override
    public void structuresexpanded$setGolden(boolean golden) {
        structuresexpanded$golden = golden;
    }
}
