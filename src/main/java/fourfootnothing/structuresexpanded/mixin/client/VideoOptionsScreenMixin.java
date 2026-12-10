package fourfootnothing.structuresexpanded.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.client.BossParticles;
import fourfootnothing.structuresexpanded.client.CloudHeight;
import net.minecraft.client.gui.screen.option.VideoOptionsScreen;
import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Arrays;

// Cloud Height (CloudHeight) and Boss Fight Particles (BossParticles) after vanilla's video options.
@Mixin(VideoOptionsScreen.class)
public abstract class VideoOptionsScreenMixin {

    @ModifyReturnValue(method = "getOptions", at = @At("RETURN"))
    private static SimpleOption<?>[] structuresexpanded$cloudHeight(SimpleOption<?>[] options) {
        SimpleOption<?>[] more = Arrays.copyOf(options, options.length + 2);
        more[options.length] = CloudHeight.OPTION;
        more[options.length + 1] = BossParticles.OPTION;
        return more;
    }
}
