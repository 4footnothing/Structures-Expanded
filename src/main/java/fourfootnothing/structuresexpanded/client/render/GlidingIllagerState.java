package fourfootnothing.structuresexpanded.client.render;

import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.jetbrains.annotations.Nullable;

// Added to illager render states: their elytra (chest stack, gliding, wing angles) as a biped state the vanilla elytra model reads, or null.
public interface GlidingIllagerState {
    @Nullable
    BipedEntityRenderState structuresexpanded$getWings();

    void structuresexpanded$setWings(@Nullable BipedEntityRenderState wings);
}
