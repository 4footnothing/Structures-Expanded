package fourfootnothing.structuresexpanded.mixin.client;

import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(GameOptions.class)
public class GameOptionsMixin {

    // Render distance slider goes twice as far (32 -> 64) with 4 GB+ of memory; at 64 a world keeps ~4x the chunks loaded (vanilla's own gate is 1 GB for 32).
    // The server side allows it in ServerChunkLoadingManagerMixin.
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/SimpleOption$ValidatingIntSliderCallbacks;<init>(IIZ)V"),
            slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=options.renderDistance"), to = @At(value = "CONSTANT", args = "stringValue=options.simulationDistance")),
            index = 1)
    private int structuresexpanded$doubleRenderDistance(int max) {
        return Runtime.getRuntime().maxMemory() >= 4_000_000_000L ? max * 2 : max;
    }
}
