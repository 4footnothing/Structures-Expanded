package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.CopperGlint;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumers;
import net.minecraft.client.render.item.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Copper Cure gear / Negotiator held items: copper / emerald glint instead of the purple one (items, shields).
// Only where those layers have reserved buffers; anywhere else the vanilla glint is used, so nothing can clash.
@Mixin(ItemRenderer.class)
public class ItemRendererMixin {

    @Inject(method = "getItemGlintConsumer", at = @At("HEAD"), cancellable = true)
    private static void structuresexpanded$copperGlint(VertexConsumerProvider provider, RenderLayer layer, boolean solid, boolean glint, CallbackInfoReturnable<VertexConsumer> cir) {
        CopperGlint.Glint colour = CopperGlint.items;
        if (glint && colour != null && provider instanceof ImmediateAccessor immediate && immediate.structuresexpanded$getLayerBuffers().containsKey(colour.item())) {
            cir.setReturnValue(VertexConsumers.union(provider.getBuffer(solid ? colour.item() : colour.entityItem()), provider.getBuffer(layer)));
        }
    }
}
