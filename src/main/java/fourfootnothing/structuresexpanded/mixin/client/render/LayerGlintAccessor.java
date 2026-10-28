package fourfootnothing.structuresexpanded.mixin.client.render;

import net.minecraft.client.render.item.ItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// Read an item layer's glint (vanilla only has a setter).
@Mixin(ItemRenderState.LayerRenderState.class)
public interface LayerGlintAccessor {
    @Accessor("glint")
    ItemRenderState.Glint structuresexpanded$getGlint();
}
