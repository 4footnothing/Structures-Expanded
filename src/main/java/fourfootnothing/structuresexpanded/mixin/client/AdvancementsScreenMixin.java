package fourfootnothing.structuresexpanded.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.advancement.AdvancementTab;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Asks the server for statistics when opened. Arrow keys / WASD pan the advancement tab (big tabs like our circle are fiddly to drag around), in any tab.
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

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$panWithKeys(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (selectedTab == null) {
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
