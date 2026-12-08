package fourfootnothing.structuresexpanded.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.client.screen.AdvancementBackground;
import fourfootnothing.structuresexpanded.client.screen.AdvancementView;
import net.minecraft.advancement.PlacedAdvancement;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.advancement.AdvancementTab;
import net.minecraft.client.gui.screen.advancement.AdvancementWidget;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A tab drawn on the bigger page (AdvancementView) and zoomed: the background tiles stay full size, the lines and icons are scaled.
// Hovering and dragging work in the zoomed space, panning is free at any zoom; a tooltip is drawn full size over its zoomed icon.
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabMixin {

    @Shadow
    @Final
    private PlacedAdvancement root;
    @Shadow
    private double originX;
    @Shadow
    private double originY;
    @Shadow
    private int minPanX;
    @Shadow
    private int minPanY;
    @Shadow
    private int maxPanX;
    @Shadow
    private int maxPanY;
    @Shadow
    private boolean initialized;
    @Unique
    private double structuresexpanded$scrollX, structuresexpanded$scrollY; // our background's scroll, page pixels: drags only, so zooming never moves it

    @ModifyConstant(method = {"render", "drawWidgetTooltip"}, constant = @Constant(intValue = 234))
    private int structuresexpanded$pageWidth(int width) {
        return AdvancementView.pageWidth();
    }

    @ModifyConstant(method = {"render", "drawWidgetTooltip"}, constant = @Constant(intValue = 113))
    private int structuresexpanded$pageHeight(int height) {
        return AdvancementView.pageHeight();
    }

    // First view: the tree centred in the zoomed page.
    @ModifyConstant(method = "render", constant = @Constant(intValue = 117))
    private int structuresexpanded$centreX(int half) {
        return Math.round(AdvancementView.pageWidth() / (2 * AdvancementView.zoom()));
    }

    @ModifyConstant(method = "render", constant = @Constant(intValue = 56))
    private int structuresexpanded$centreY(int half) {
        return Math.round(AdvancementView.pageHeight() / (2 * AdvancementView.zoom()));
    }

    // Our tab's background: a gradient of stone kinds over the tree, centred on its root icon, stone above and deepslate below (AdvancementBackground).
    // The tiles scroll with drags only (vanilla's follow the tree's origin, which zooming moves too); each takes its band from the spot of the tree
    // under it, so the gradient pans and zooms with the tree and the copper ingot stays on its middle.
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V"))
    private void structuresexpanded$background(DrawContext context, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int width, int height,
                                               int textureWidth, int textureHeight, Operation<Void> original) {
        if (root.getAdvancementEntry().id().equals(Structuresexpanded.id("root"))) {
            int col = (x - MathHelper.floor(originX) % 16) / 16, row = (y - MathHelper.floor(originY) % 16) / 16; // vanilla's tile index (from -1)
            int scrollX = MathHelper.floor(structuresexpanded$scrollX), scrollY = MathHelper.floor(structuresexpanded$scrollY);
            x = Math.floorMod(scrollX, 16) + 16 * col;
            y = Math.floorMod(scrollY, 16) + 16 * row;
            texture = AdvancementBackground.tile(col - Math.floorDiv(scrollX, 16), row - Math.floorDiv(scrollY, 16), structuresexpanded$depth((y + 8) / AdvancementView.zoom() - originY));
        }
        original.call(context, pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }

    // A tree y (widget pixels) in the gradient: 0.5 at the root icon's middle, 0 / 1 past the tree's farther edge above / below it.
    @Unique
    private double structuresexpanded$depth(double treeY) {
        double centre = root.getAdvancement().display().map(display -> MathHelper.floor(display.getY() * 27.0F) + 13.0).orElse(0.0); // as AdvancementWidget places it
        double half = Math.max(16, Math.max(centre - minPanY, maxPanY - centre));
        return 0.5 + (treeY - centre) / (2 * half);
    }

    // Background tiles across the bigger page.
    @ModifyConstant(method = "render", constant = @Constant(intValue = 15))
    private int structuresexpanded$tilesAcross(int tiles) {
        return AdvancementView.pageWidth() / 16 + 2;
    }

    @ModifyConstant(method = "render", constant = @Constant(intValue = 8))
    private int structuresexpanded$tilesDown(int tiles) {
        return AdvancementView.pageHeight() / 16 + 2;
    }

    @Inject(method = "render", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/screen/advancement/AdvancementWidget;renderLines(Lnet/minecraft/client/gui/DrawContext;IIZ)V"))
    private void structuresexpanded$zoom(DrawContext context, int x, int y, CallbackInfo ci) {
        context.getMatrices().scale(AdvancementView.zoom(), AdvancementView.zoom()); // undone by vanilla's popMatrix
    }

    // Free panning at any zoom, the drag followed exactly: the tree can go until its edge reaches the middle of the page (vanilla only
    // pans a tree bigger than the page and stops at its edges, which left a zoomed-out tree stuck off centre).
    @Inject(method = "move", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$move(double offsetX, double offsetY, CallbackInfo ci) {
        ci.cancel();
        if (!initialized) { // a key held while opening (walking with W): the first render centres the tree anyway, the background must stay with it
            return;
        }
        float zoom = AdvancementView.zoom();
        double halfWidth = AdvancementView.pageWidth() / (2.0 * zoom), halfHeight = AdvancementView.pageHeight() / (2.0 * zoom), oldX = originX, oldY = originY;
        originX = MathHelper.clamp(originX + offsetX / zoom, halfWidth - maxPanX, halfWidth - minPanX);
        originY = MathHelper.clamp(originY + offsetY / zoom, halfHeight - maxPanY, halfHeight - minPanY);
        if (!AdvancementView.zooming) {
            structuresexpanded$scrollX += (originX - oldX) * zoom; // as far as the tree moved on screen
            structuresexpanded$scrollY += (originY - oldY) * zoom;
        }
    }

    @Redirect(method = "drawWidgetTooltip", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/advancement/AdvancementWidget;shouldRender(IIII)Z"))
    private boolean structuresexpanded$hover(AdvancementWidget widget, int originX, int originY, int mouseX, int mouseY) {
        return widget.shouldRender(originX, originY, (int) (mouseX / AdvancementView.zoom()), (int) (mouseY / AdvancementView.zoom()));
    }

    @Redirect(method = "drawWidgetTooltip", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/advancement/AdvancementWidget;drawTooltip(Lnet/minecraft/client/gui/DrawContext;IIFII)V"))
    private void structuresexpanded$tooltip(AdvancementWidget widget, DrawContext context, int originX, int originY, float alpha, int x, int y) {
        float zoom = AdvancementView.zoom();
        widget.drawTooltip(context, Math.round((originX + widget.getX()) * zoom) - widget.getX(),
                Math.round((originY + widget.getY()) * zoom) - widget.getY(), alpha, x, y);
    }
}
