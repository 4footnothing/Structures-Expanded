package fourfootnothing.structuresexpanded.mixin.client;

import fourfootnothing.structuresexpanded.client.music.JukeboxTunes;
import net.minecraft.block.jukebox.JukeboxSong;
import net.minecraft.client.world.WorldEventHandler;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A jukebox starting or stopping a song: our music discs' note block tunes start or stop with it (JukeboxTunes).
@Mixin(WorldEventHandler.class)
public class WorldEventHandlerMixin {

    @Inject(method = "playJukeboxSong", at = @At("TAIL"))
    private void structuresexpanded$playTune(RegistryEntry<JukeboxSong> song, BlockPos pos, CallbackInfo ci) {
        JukeboxTunes.start(song, pos);
    }

    @Inject(method = "stopJukeboxSong", at = @At("HEAD"))
    private void structuresexpanded$stopTune(BlockPos pos, CallbackInfo ci) {
        JukeboxTunes.stop(pos);
    }
}
