package fourfootnothing.structuresexpanded.client.music;

import fourfootnothing.structuresexpanded.item.MusicDiscs;
import net.minecraft.block.jukebox.JukeboxSong;
import net.minecraft.registry.RegistryKey;

import java.util.Map;

import static fourfootnothing.structuresexpanded.client.music.NoteTune.of;
import static fourfootnothing.structuresexpanded.client.music.NoteTune.part;
import static fourfootnothing.structuresexpanded.client.music.NoteTune.rep;
import static fourfootnothing.structuresexpanded.client.music.StructureBossTunes.*;

// The music disc songs, played by JukeboxTunes. Each jukebox_song json's length_in_seconds must match its tune:
// bars x 16 steps x step ticks x plays / 20 (all four here: 8 bars of 3-tick steps = 19.2 s a play).
public class DiscTunes {

    // ---------- Thick Ice: a slow viking chant over war drums (D dorian) ----------

    // Dm Dm C Dm Bb C Dm Dm, note block notes: 8 = D, 6 = C, 4 = Bb.
    private static final String ICE_THEME =
            "8 . . . 8 . 11 . 13 . . . 15 . . .|13 . 11 . 10 . 8 . . . . . . . . .|6 . . . 6 . 10 . 13 . . . 11 . 10 .|8 . . . . . . . 3 . 6 . 8 . . ."
            + "|16 . . . 15 . 13 . 11 . . . 13 . 15 .|18 . . . 17 . 15 . 13 . . . . . . .|15 . 13 . 11 . 13 . 15 . . . 18 . 20 .|20 . . . . . . . 8 . . . . . . .";

    // Boom-boom-clap drums, powder snow shakers, a didgeridoo drone, the theme on flute over a guitar an octave down,
    // icy xylophone joining every other play, a deep goat horn every 4 bars and cracking ice every 8.
    private static final NoteTune THICK_ICE = of(3, new int[] {8, 8, 6, 8, 4, 6, 8, 8},
            part(KICK, 1.0F, rep("8 . . . 8 . . . . . . . 8 . 8 .", 7) + "|8 . . . 8 . . . 8 . 8 . 8 8 8 8"),
            part(SNARE, 0.6F, ". . . . . . . . x . . . . . . ."),
            part(SNOW, 0.3F, ". . x . . . x . . . x . . . x ."),
            part(BASS, 0.9F, "r . . . . . r . r . . . f . . ."),
            part(DRONE, 0.55F, "r . . . . . . . . . . . . . . ."),
            part(CHIME, 0.4F, "R . . . . . . . f . . . . . . ."),
            part(GUITAR, 0.5F, ICE_THEME),
            part(FLUTE, 0.75F, ICE_THEME),
            part(IRON, 0.5F, 1, ICE_THEME),
            part(GOAT_HORN, 0.35F, "r . . . . . . . . . . . . . . .|" + rep(EMPTY, 3)),
            part(GLASS, 0.2F, rep(EMPTY, 7) + "|. . . . . . . . x . . . . . . .")).times(6);

    // ---------- Marching Army: a heavy pillager march (G minor) ----------

    // Gm Gm Eb F Gm Gm Cm D, note block notes: 1 = G, 9 = Eb, 11 = F, 6 = C, 8 = D.
    private static final String MARCH_THEME =
            "13 . . 13 13 . . . 16 . . . 20 . . .|18 . 16 . 15 . 16 . 13 . . . . . . .|21 . . 21 21 . . . 20 . . . 18 . . .|23 . . . 21 . 20 . 18 . . . 15 . . ."
            + "|13 . . 13 13 . . . 16 . . . 20 . . .|23 . 21 . 20 . 18 . 16 . . . 20 . . .|18 . . 18 21 . . . 18 . 16 . 15 . 18 .|20 . . . 15 . . . 12 . 15 . 20 . . .";

    // A kick on every beat, marching snare with a roll every 8 bars, golem-stomp boots, oom-pah bass and banjo,
    // the theme on flute and guitar (bells join every other play), a raid horn every 8 bars.
    private static final NoteTune MARCHING_ARMY = of(3, new int[] {1, 1, 9, 11, 1, 1, 6, 8},
            part(KICK, 1.0F, rep("6 . . . 6 . . . 6 . . . 6 . . .", 7) + "|6 . . . 6 . . . 6 . 6 . 6 6 6 6"),
            part(SNARE, 0.65F, rep(". . . . x . . x . . . . x . x x", 7) + "|x x x x x . x . x x x x x x x x"),
            part(HAT, 0.35F, ". . x . . . x . . . x . . . x ."),
            part(STOMP, 0.8F, "x . . . . . . . x . . . . . . ."),
            part(BASS, 0.95F, "r . . . f . . . r . . . f . r ."),
            part(BANJO, 0.45F, ". . R . . . R . . . R . . . R ."),
            part(DRONE, 0.5F, "r . . . . . . . r . . . . . . ."),
            part(GUITAR, 0.5F, MARCH_THEME),
            part(FLUTE, 0.8F, MARCH_THEME),
            part(BELL, 0.35F, 1, MARCH_THEME),
            part(RAID_HORN, 0.3F, "x . . . . . . . . . . . . . . .|" + rep(EMPTY, 7))).times(6);

    static final Map<RegistryKey<JukeboxSong>, NoteTune> TUNES = Map.of(
            MusicDiscs.song("thick_ice"), THICK_ICE,
            MusicDiscs.song("safety"), GOLEM_VICTORY.without(HMM, HAMMER).times(4), // the tune after the golem falls, without the hums and hammers
            MusicDiscs.song("retreating_army"), CAMP_VICTORY.times(4), // the tune after Alexnoseder falls
            MusicDiscs.song("marching_army"), MARCHING_ARMY);
}
