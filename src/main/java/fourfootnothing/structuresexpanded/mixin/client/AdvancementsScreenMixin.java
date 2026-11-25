package fourfootnothing.structuresexpanded.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import fourfootnothing.structuresexpanded.client.screen.AdvancementView;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.advancement.AdvancementTab;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Asks the server for statistics when opened. Arrow keys / WASD pan the advancement tab (big tabs like our circle are fiddly to drag around), in any tab.
// The window is as big as the screen allows and the scroll wheel or +/- zoom the tab (AdvancementView, AdvancementTabMixin).
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenMixin {

    private static final double STEP = 24;

    @Shadow
    private AdvancementTab selectedTab;

    // Fresh statistics for the counting advancements' tooltips (AdvancementWidgetMixin), like opening the Statistics screen does.
    @Inject(method = "init", at = @At("TAIL"))
    private void structuresexpanded$requestStats(CallbackInfo ci) {
        ClientPlayNetworkHandler network = MinecraftClient.getInstance().getNetworkHandler();
        if (network != null) {
            network.sendPacket(new ClientStatusC2SPacket(ClientStatusC2SPacket.Mode.REQUEST_STATS));
        }
    }

    // The window fills the screen (AdvancementView), sized when the screen opens or the game window changes size.
    @Inject(method = "init", at = @At("HEAD"))
    private void structuresexpanded$resize(CallbackInfo ci) {
        Screen screen = (Screen) (Object) this;
        AdvancementView.resize(screen.width, screen.height);
    }

    @ModifyConstant(method = {"render", "mouseClicked"}, constant = @Constant(intValue = 252))
    private int structuresexpanded$windowWidth(int width) {
        return AdvancementView.width();
    }

    @ModifyConstant(method = {"render", "mouseClicked"}, constant = @Constant(intValue = 140))
    private int structuresexpanded$windowHeight(int height) {
        return AdvancementView.height();
    }

    @ModifyConstant(method = "drawAdvancementTree", constant = @Constant(intValue = 234))
    private int structuresexpanded$pageWidth(int width) {
        return AdvancementView.pageWidth();
    }

    @ModifyConstant(method = "drawAdvancementTree", constant = @Constant(intValue = 113))
    private int structuresexpanded$pageHeight(int height) {
        return AdvancementView.pageHeight();
    }

    @ModifyConstant(method = "drawAdvancementTree", constant = @Constant(intValue = 117))
    private int structuresexpanded$pageCentreX(int x) {
        return AdvancementView.pageWidth() / 2;
    }

    @ModifyConstant(method = "drawAdvancementTree", constant = @Constant(intValue = 56))
    private int structuresexpanded$pageCentreY(int y) {
        return AdvancementView.pageHeight() / 2;
    }

    @WrapOperation(method = "drawWindow", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V"))
    private void structuresexpanded$stretchWindow(DrawContext context, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
                                                  int width, int height, int textureWidth, int textureHeight, Operation<Void> original) {
        AdvancementView.drawWindow(context, pipeline, texture, x, y);
    }

    // The scroll wheel zooms the tab (vanilla's scrolling panned it; dragging and WASD / arrows still do).
    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$zoomWithWheel(double mouseX, double mouseY, double horizontalAmount, double verticalAmount, CallbackInfoReturnable<Boolean> cir) {
        if (selectedTab != null) {
            structuresexpanded$zoom(verticalAmount);
            cir.setReturnValue(true);
        }
    }

    // Keeps the middle of the page on the same spot of the tree.
    @Unique
    private void structuresexpanded$zoom(double steps) {
        float kept = 1 - 1 / AdvancementView.zoomBy(steps); // 1 - new / old
        AdvancementView.zooming = true;
        selectedTab.move(AdvancementView.pageWidth() / 2.0 * kept, AdvancementView.pageHeight() / 2.0 * kept);
        AdvancementView.zooming = false;
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$panWithKeys(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (selectedTab == null) {
            return;
        }
        double zoomSteps = switch (keyCode) {
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> 1;
            case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> -1;
            default -> 0;
        };
        if (zoomSteps != 0) {
            structuresexpanded$zoom(zoomSteps);
            cir.setReturnValue(true);
            return;
        }
        double dx = switch (keyCode) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> STEP;
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> -STEP;
            default -> 0;
        };
        double dy = switch (keyCode) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> STEP;
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> -STEP;
            default -> 0;
        };
        if (dx != 0 || dy != 0) {
            selectedTab.move(dx, dy);
            cir.setReturnValue(true);
        }
    }
}
