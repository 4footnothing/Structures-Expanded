package fourfootnothing.structuresexpanded.client.music;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.jukebox.JukeboxSong;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

// Plays the music discs' note block tunes (DiscTunes) at the jukebox. The jukebox itself plays the silent intentionally_empty sound,
// so "Now playing", comparators and hoppers work as usual; WorldEventHandlerMixin says where a song starts or stops.
public class JukeboxTunes {

    private static final double RANGE = 64; // fades out with distance like a record
    private static final Map<RegistryKey<JukeboxSong>, NoteTune> TUNES = DiscTunes.TUNES; // loaded at client start so a bad pattern fails right away
    private static final Map<BlockPos, Playing> PLAYING = new HashMap<>();

    private static final class Playing {
        final NoteTune tune;
        final Vec3d at;
        final ClientWorld world;
        final NoteTune.Player player;

        Playing(NoteTune tune, Vec3d at, ClientWorld world) {
            this.tune = tune;
            this.at = at;
            this.world = world;
            this.player = new NoteTune.Player(at);
        }
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(JukeboxTunes::tick);
    }

    public static void start(RegistryEntry<JukeboxSong> song, BlockPos pos) {
        ClientWorld world = MinecraftClient.getInstance().world;
        NoteTune tune = song.getKey().map(TUNES::get).orElse(null);
        if (tune != null && world != null) {
            PLAYING.put(pos.toImmutable(), new Playing(tune, Vec3d.ofCenter(pos), world));
        }
    }

    // Disc taken out or jukebox broken: silent at once, like a record (no fade).
    public static void stop(BlockPos pos) {
        Playing playing = PLAYING.remove(pos);
        if (playing != null) {
            playing.player.cut(MinecraftClient.getInstance());
        }
    }

    private static void tick(MinecraftClient client) {
        if (client.isPaused()) {
            return;
        }
        PLAYING.values().removeIf(p -> p.world != client.world || client.player == null); // left the world or dimension
        for (Playing p : PLAYING.values()) {
            p.player.tick(client, p.tune, (float) MathHelper.clamp(1 - client.player.getEyePos().distanceTo(p.at) / RANGE, 0, 1));
        }
    }
}
