package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.CopperGlint;
import fourfootnothing.structuresexpanded.client.render.CopperItemState;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Remembers the coloured glint per item and switches ItemRendererMixin's layers to it while the item is drawn.
@Mixin(ItemRenderState.class)
public abstract class ItemRenderStateMixin implements CopperItemState {

    @Shadow
    private int layerCount;
    @Shadow
    private ItemRenderState.LayerRenderState[] layers;

    @Shadow
    public abstract void markAnimated();

    @Shadow
    public abstract void addModelKey(Object key);

    @Unique
    private CopperGlint.Glint structuresexpanded$glint;

    @Override
    public void structuresexpanded$applyCopperGlint(CopperGlint.Glint glint) {
        structuresexpanded$glint = glint;
        for (int i = 0; i < layerCount; i++) {
            if (((LayerGlintAccessor) layers[i]).structuresexpanded$getGlint() == ItemRenderState.Glint.NONE) {
                layers[i].setGlint(ItemRenderState.Glint.STANDARD);
            }
        }
        markAnimated(); // glint moves, so GUI icons are redrawn every frame (like enchanted items)
        addModelKey("structuresexpanded:" + glint.name() + "_glint");
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void structuresexpanded$resetCopper(CallbackInfo ci) {
        structuresexpanded$glint = null;
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void structuresexpanded$startCopper(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, int overlay, CallbackInfo ci) {
        CopperGlint.items = structuresexpanded$glint;
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void structuresexpanded$endCopper(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, int overlay, CallbackInfo ci) {
        CopperGlint.items = null;
    }
}
