package fourfootnothing.structuresexpanded.client.music;

import com.google.gson.JsonParser;
import fourfootnothing.structuresexpanded.item.MusicDiscs;
import net.minecraft.block.jukebox.JukeboxSong;
import net.minecraft.registry.RegistryKey;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;

import static fourfootnothing.structuresexpanded.client.music.NoteTune.of;
import static fourfootnothing.structuresexpanded.client.music.NoteTune.part;
import static fourfootnothing.structuresexpanded.client.music.NoteTune.rep;
import static fourfootnothing.structuresexpanded.client.music.StructureBossTunes.*;

// The music disc songs, played by JukeboxTunes. Each jukebox_song json's length_in_seconds must match its tune:
// bars x 16 steps x step ticks x plays / 20 (3-tick steps: 2.4 s a bar; Thick Ice 40 bars once = 96 s, the others 8 bars = 19.2 s a play).
public class DiscTunes {

    // ---------- Thick Ice: a viking song on note blocks (D minor), 40 bars played once ----------
    // Intro 4 (ice chimes over a drone, lone war drums) - verse 8 (the theme on flute) - build 4 (drums roll, flute climbs) -
    // chorus 8 (the anthem, boom-boom-clap) - bridge 4 (chime and xylophone arpeggios, drums out) - last chorus 8 (bells on top) - outro 4.

    // Bar roots, note block notes: 8 = D, 6 = C, 4 = Bb, 3 = A, 11 = F.
    private static final int[] ICE_ROOTS = {8, 8, 8, 8, 8, 8, 6, 8, 4, 6, 8, 8, 4, 6, 4, 3, 8, 4, 11, 6, 8, 4, 6, 8, 4, 4, 3, 3, 8, 4, 11, 6, 8, 4, 6, 8, 8, 8, 8, 8};
    private static final int[] ICE_SECTIONS = {4, 8, 4, 8, 4, 8, 4}; // bars: intro, verse, build, chorus, bridge, last chorus, outro

    // Dm Dm C Dm Bb C Dm Dm
    private static final String ICE_THEME =
            "8 . . . 8 . 11 . 13 . . . 15 . . .|13 . 11 . 10 . 8 . . . . . . . . .|6 . . . 6 . 10 . 13 . . . 11 . 10 .|8 . . . . . . . 3 . 6 . 8 . . ."
            + "|16 . . . 15 . 13 . 11 . . . 13 . 15 .|18 . . . 17 . 15 . 13 . . . . . . .|15 . 13 . 11 . 13 . 15 . . . 18 . 20 .|20 . . . . . . . 8 . . . . . . .";
    // Dm Bb F C Dm Bb C Dm
    private static final String ICE_CHORUS =
            "20 . . . 20 . 22 . 23 . . . 22 . 20 .|16 . . . . . 18 . 20 . . . 16 . . .|23 . . . 22 . 20 . 18 . . . 20 . 23 .|22 . . . . . 18 . 15 . . . . . . ."
            + "|20 . . . 20 . 22 . 23 . . . 20 . 23 .|23 . . . 20 . 18 . 16 . . . 18 . 20 .|18 . . . 15 . 18 . 22 . . . 20 . 18 .|20 . . . . . . . . . . . 8 . 10 .";
    private static final String ICE_TWINKLE = "20 . . 23 . . 22 . . 20 . . 15 . . .|. . . . 18 . . . 20 . . . . . . .";
    private static final String ICE_STOMP = "8 . . . 8 . . . . . . . 8 . 8 .|8 . . . 8 . . . . . . . 8 . 8 8";
    private static final String ICE_CLAP = ". . . . . . . . x . . . . . . x|. . . . . . . . x . . . . . x x";
    private static final String BOOM = "8 . . . . . . . . . . . . . . .";

    private static final NoteTune THICK_ICE = of(3, ICE_ROOTS,
            part(KICK, 1.0F, ice(BOOM + "|" + BOOM + "|8 . . . . . . . 8 . . . . . . .|8 . . . . . . . 8 . . . 8 . 8 .", "8 . . . 8 . . . . . . . 8 . 8 .",
                    rep("8 . . . 8 . . . 8 . . . 8 . . .", 2) + "|8 . 8 . 8 . 8 . 8 . 8 . 8 . 8 .|8 8 8 8 8 8 8 8 8 . . . . . . .",
                    ICE_STOMP, BOOM, ICE_STOMP, rep(BOOM, 2) + "|8 . . . . . . . 8 . . . . . . .|" + BOOM)),
            part(SNARE, 0.65F, ice(EMPTY, ". . . . . . . . x . . . . . . .", rep(EMPTY, 2) + "|. . . . x . . . . . . . x . . .|x . x . x . x . x x x x x x x x",
                    ICE_CLAP, EMPTY, ICE_CLAP, EMPTY)),
            part(BASS, 0.9F, ice(rep(EMPTY, 2) + "|r . . . . . . . . . . . . . . .", "r . . . . . r . r . . . f . . .", "r . r . r . r . r . r . r . r .",
                    "r . . . r . . . r . . . f . r .", "r . . . . . . . . . . . . . . .", "r . . . r . . . r . . . f . r .", "r . . . . . . . . . . . . . . .")),
            part(DRONE, 0.5F, "r . . . . . . . . . . . . . . ."),
            part(CHIME, 0.45F, ice(ICE_TWINKLE, "R . . . . . . . f . . . . . . .", EMPTY, "R . . . . . . . . . . . . . . .",
                    rep("16 . 20 . 23 . 20 . 16 . 20 . 23 . 20 .", 2) + "|" + rep("15 . 19 . 22 . 19 . 15 . 19 . 22 . 19 .", 2),
                    "R . . . f . . . R . . . f . . .", ICE_TWINKLE + "|20 . . . . . . . . . . . . . . .|" + EMPTY)),
            part(IRON, 0.4F, ice(EMPTY, EMPTY, EMPTY, EMPTY, "R . . . . . . . R . . . . . . .", "R . f . R . f . R . f . R . f .", EMPTY)),
            part(FLUTE, 0.8F, ice(EMPTY, ICE_THEME,
                    "11 . . . . . . . 13 . . . . . . .|15 . . . . . . . 16 . . . . . . .|16 . . . 15 . . . 13 . . . 11 . . .|15 . . . . . . . 19 . . . . . . .",
                    ICE_CHORUS, "11 . . . . . . . 10 . . . . . . .|8 . . . . . . . 10 . . . 11 . . .|13 . . . . . . . 10 . . . . . . .|7 . . . . . . . 10 . . . 13 . 15 .",
                    ICE_CHORUS, "20 . . . . . . . 15 . . . . . . .|16 . . . . . . . 15 . . . . . . .|11 . . . 10 . . . 8 . . . . . . .|" + EMPTY)),
            part(GUITAR, 0.5F, ice(EMPTY, ICE_THEME, "r . . . r . . . r . . . r . . .", ICE_CHORUS, EMPTY, ICE_CHORUS, EMPTY)),
            part(BELL, 0.35F, ice(EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, ICE_CHORUS, EMPTY))).once();

    // The whole song for one part: each section's pattern repeated (or cut) to its length in bars.
    private static String ice(String... sections) {
        StringBuilder song = new StringBuilder();
        for (int i = 0; i < ICE_SECTIONS.length; i++) {
            String[] bars = sections[i].split("\\|");
            for (int bar = 0; bar < ICE_SECTIONS[i]; bar++) {
                song.append(song.isEmpty() ? "" : "|").append(bars[bar % bars.length]);
            }
        }
        return song.toString();
    }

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

    static { // a length that disagrees cuts the tune short (the server stops the song) or keeps the jukebox on in silence: fail at client start
        TUNES.forEach((song, tune) -> {
            String file = "/data/" + song.getValue().getNamespace() + "/jukebox_song/" + song.getValue().getPath() + ".json";
            try (InputStream in = Objects.requireNonNull(DiscTunes.class.getResourceAsStream(file), file)) {
                double json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().get("length_in_seconds").getAsDouble();
                double tuneSeconds = tune.loopTicks() * tune.plays() / 20.0;
                if (Math.abs(json - tuneSeconds) > 0.01) {
                    throw new IllegalStateException(file + " length_in_seconds is " + json + ", its tune lasts " + tuneSeconds);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }
}
