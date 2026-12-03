package fourfootnothing.structuresexpanded.mixin.block;

import fourfootnothing.structuresexpanded.advancement.MusicAdvancements;
import net.minecraft.block.BlockState;
import net.minecraft.block.jukebox.JukeboxManager;
import net.minecraft.block.jukebox.JukeboxSong;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A jukebox's song for the music advancements: started, each second, finished (before vanilla stops it) or stopped early.
@Mixin(JukeboxManager.class)
public abstract class JukeboxManagerMixin {

    @Shadow
    private long ticksSinceSongStarted;
    @Shadow
    private RegistryEntry<JukeboxSong> song;
    @Shadow
    @Final
    private BlockPos pos;

    @Inject(method = "startPlaying", at = @At("TAIL"))
    private void structuresexpanded$started(WorldAccess world, RegistryEntry<JukeboxSong> started, CallbackInfo ci) {
        if (world instanceof ServerWorld server) {
            MusicAdvancements.started((JukeboxManager) (Object) this, server, pos, started);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void structuresexpanded$tick(WorldAccess world, BlockState state, CallbackInfo ci) {
        if (song != null && world instanceof ServerWorld) {
            if (song.value().shouldStopPlaying(ticksSinceSongStarted)) {
                MusicAdvancements.finished((JukeboxManager) (Object) this);
            } else if (ticksSinceSongStarted % 20 == 0) {
                MusicAdvancements.second((JukeboxManager) (Object) this);
            }
        }
    }

    @Inject(method = "stopPlaying", at = @At("HEAD"))
    private void structuresexpanded$stopped(WorldAccess world, BlockState state, CallbackInfo ci) {
        MusicAdvancements.stopped((JukeboxManager) (Object) this);
    }
}
