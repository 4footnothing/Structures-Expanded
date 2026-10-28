package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.CopperGlint;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// Copper Cure / Negotiator: worn armour always shimmers, copper / emerald instead of the purple enchantment glint.
// The coloured layer has no reserved buffer, so it can't be drawn at the same time as the armour (vanilla glint can):
// the armour is drawn first, then the same model again into the copper glint layer.
@Mixin(EquipmentRenderer.class)
public class EquipmentRendererMixin {

    // The full render method (the shorter overload just calls this one).
    private static final String RENDER = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/util/Identifier;)V";

    @Unique
    private VertexConsumerProvider structuresexpanded$copperProvider; // set when the current armour layer needs a copper pass

    @Redirect(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;hasGlint()Z"))
    private boolean structuresexpanded$copperShimmer(ItemStack stack) {
        return stack.hasGlint() || CopperGlint.armour != null;
    }

    @Redirect(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/ItemRenderer;getArmorGlintConsumer(Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/client/render/RenderLayer;Z)Lnet/minecraft/client/render/VertexConsumer;"))
    private VertexConsumer structuresexpanded$plainArmourFirst(VertexConsumerProvider provider, RenderLayer layer, boolean glint) {
        if (CopperGlint.armour != null && glint) {
            structuresexpanded$copperProvider = provider;
            return provider.getBuffer(layer);
        }
        structuresexpanded$copperProvider = null;
        return ItemRenderer.getArmorGlintConsumer(provider, layer, glint);
    }

    // The armour layer's model.render (trims use a different overload): draw it, then the copper shimmer pass.
    @Redirect(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/Model;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V"))
    private void structuresexpanded$copperPass(Model model, MatrixStack matrices, VertexConsumer consumer, int light, int overlay, int color) {
        model.render(matrices, consumer, light, overlay, color);
        if (structuresexpanded$copperProvider != null) {
            model.render(matrices, structuresexpanded$copperProvider.getBuffer(CopperGlint.armour.armor()), light, overlay, color);
            structuresexpanded$copperProvider = null;
        }
    }
}
