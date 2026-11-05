package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.GlidingIllagerState;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.IllagerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(IllagerEntityRenderState.class)
public class IllagerEntityRenderStateMixin implements GlidingIllagerState {

    @Unique
    private BipedEntityRenderState structuresexpanded$wings;

    @Override
    public BipedEntityRenderState structuresexpanded$getWings() {
        return structuresexpanded$wings;
    }

    @Override
    public void structuresexpanded$setWings(BipedEntityRenderState wings) {
        structuresexpanded$wings = wings;
    }
}
