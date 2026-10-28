package fourfootnothing.structuresexpanded.mixin.client;

import fourfootnothing.structuresexpanded.client.screen.StructuresSettingsScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.tab.GridScreenTab;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Adds a "Structures Expanded Settings" button under Game Rules / Experiments / Data Packs on the Create World "More" tab.
@Mixin(targets = "net.minecraft.client.gui.screen.world.CreateWorldScreen$MoreTab")
public abstract class CreateWorldMoreTabMixin extends GridScreenTab {

    private CreateWorldMoreTabMixin(Text title) {
        super(title);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void structuresexpanded$addSettingsButton(CreateWorldScreen screen, CallbackInfo ci) {
        grid.add(ButtonWidget.builder(Text.translatable("structuresexpanded.settings.title"), button -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.currentScreen instanceof CreateWorldScreen createWorld) {
                client.setScreen(new StructuresSettingsScreen(createWorld, createWorld.getWorldCreator()));
            }
        }).width(210).build(), 3, 0);
    }
}
