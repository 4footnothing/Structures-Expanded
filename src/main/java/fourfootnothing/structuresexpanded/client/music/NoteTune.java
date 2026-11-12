package fourfootnothing.structuresexpanded.client.music;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// A looping tune played live from game sounds (note blocks, horns, villagers...), written as text.
// Bars of 16 steps; each bar has a chord root (note block note) that parts can follow.
// Pattern tokens, one per step, bars split by "|" (a shorter pattern repeats): "." rest, "x" normal pitch,
// 0-24 a note block note (12 = normal pitch), "r" the bar's root, "R" root an octave up, "f" root's fifth.
// plays: times it plays through before going quiet, 0 = loops forever.
public record NoteTune(int stepTicks, int[] roots, List<Part> parts, int plays) {

    public static final int STEPS = 16;
    private static final int REST = -1, ROOT = -2, ROOT_UP = -3, FIFTH = -4;
    private static final Random RANDOM = Random.create();

    // loops: -1 every loop, 0 / 1 only on even / odd loops (to vary repeats). level: only played once the tune's intensity is that high (0 = always).
    public record Part(Identifier sound, float volume, int loops, int level, int[][] bars) {
    }

    public static NoteTune of(int stepTicks, int[] roots, Part... parts) {
        return new NoteTune(stepTicks, roots, List.of(parts), 0);
    }

    // Plays through once, then stays quiet while the server keeps asking for it.
    public NoteTune once() {
        return times(1);
    }

    public NoteTune times(int plays) {
        return new NoteTune(stepTicks, roots, parts, plays);
    }

    // The same tune with the parts played on these sounds left out.
    public NoteTune without(String... sounds) {
        List<Identifier> drop = Arrays.stream(sounds).map(Identifier::ofVanilla).toList();
        return new NoteTune(stepTicks, roots, parts.stream().filter(part -> !drop.contains(part.sound())).toList(), plays);
    }

    public static Part part(String sound, float volume, String pattern) {
        return part(sound, volume, -1, pattern);
    }

    public static Part part(String sound, float volume, int loops, String pattern) {
        String[] bars = pattern.split("\\|");
        int[][] notes = new int[bars.length][];
        for (int bar = 0; bar < bars.length; bar++) {
            String[] tokens = bars[bar].trim().split(" +");
            if (tokens.length != STEPS) {
                throw new IllegalStateException(sound + " bar " + bar + " has " + tokens.length + " steps, not " + STEPS);
            }
            notes[bar] = Arrays.stream(tokens).mapToInt(NoteTune::token).toArray();
        }
        return new Part(Identifier.ofVanilla(sound), volume, loops, 0, notes);
    }

    // The part as an extra layer, joining in at this intensity (Player.level) without the tune starting over.
    public static Part from(int level, Part part) {
        return new Part(part.sound(), part.volume(), part.loops(), level, part.bars());
    }

    // bar repeated n times, as a pattern.
    public static String rep(String bar, int n) {
        return String.join("|", java.util.Collections.nCopies(n, bar));
    }

    private static int token(String token) {
        return switch (token) {
            case "." -> REST;
            case "x" -> 12;
            case "r" -> ROOT;
            case "R" -> ROOT_UP;
            case "f" -> FIFTH;
            default -> {
                int note = Integer.parseInt(token);
                if (note < 0 || note > 24) {
                    throw new IllegalStateException("Note " + note + " is outside 0-24");
                }
                yield note;
            }
        };
    }

    int bars() {
        return roots.length;
    }

    int loopTicks() {
        return roots.length * STEPS * stepTicks;
    }

    // at: where it plays (a jukebox, the caller fades the volume with distance; its sounds go into jukeboxSounds), null = at the player's head.
    void playStep(MinecraftClient client, int index, int loop, int level, float volume, @Nullable Vec3d at, List<SoundInstance> jukeboxSounds) {
        if (volume <= 0) {
            return;
        }
        int bar = index / STEPS, step = index % STEPS, root = roots[bar];
        for (Part part : parts) {
            if (part.level() > level || part.loops() >= 0 && loop % 2 != part.loops()) {
                continue;
            }
            int token = part.bars()[bar % part.bars().length][step];
            int note = switch (token) {
                case ROOT -> root;
                case ROOT_UP -> root + 12;
                case FIFTH -> root + 7;
                default -> token;
            };
            if (note == REST) {
                continue;
            }
            while (note > 24) {
                note -= 12;
            }
            float pitch = (float) Math.pow(2.0, (note - 12) / 12.0);
            if (at == null) {
                client.getSoundManager().play(new PositionedSoundInstance(part.sound(), SoundCategory.AMBIENT, volume * part.volume(), pitch, RANDOM,
                        false, 0, SoundInstance.AttenuationType.NONE, 0, 0, 0, true)); // at the player's head, no distance fade
            } else {
                SoundInstance sound = new PositionedSoundInstance(part.sound(), SoundCategory.RECORDS, volume * part.volume(), pitch, RANDOM,
                        false, 0, SoundInstance.AttenuationType.NONE, at.x, at.y, at.z, false);
                client.getSoundManager().play(sound);
                jukeboxSounds.add(sound);
            }
        }
    }

    // Plays one tune at a time: fades in, switches tunes on the next bar line, fades out when told null.
    static class Player {

        private static final float FADE_IN = 1.0F / 40.0F, FADE_OUT = 1.0F / 60.0F; // 2s in, 3s out

        private final @Nullable Vec3d at;
        private final List<SoundInstance> sounds = new ArrayList<>(); // jukebox notes still ringing, so cut() can silence them
        private NoteTune playing;
        private NoteTune finished; // a once-tune that ended: not restarted until something else is asked for
        private int tick, loops;
        private float volume;
        int level; // the playing tune's intensity: parts from a higher level stay silent

        Player() {
            this(null);
        }

        Player(@Nullable Vec3d at) {
            this.at = at;
        }

        // Every unpaused client tick.
        void tick(MinecraftClient client, @Nullable NoteTune target, float maxVolume) {
            if (target != finished) {
                finished = null;
            } else {
                target = null;
            }
            if (target != playing && (playing == null || volume <= 0 || (target != null && tick % (playing.stepTicks() * STEPS) == 0))) {
                playing = target;
                tick = 0;
                loops = 0;
            }
            volume = target == null ? Math.max(0, volume - FADE_OUT) : Math.min(1, volume + FADE_IN);
            sounds.removeIf(sound -> !client.getSoundManager().isPlaying(sound));
            if (playing == null || volume <= 0) {
                return;
            }
            if (tick % playing.stepTicks() == 0) {
                playing.playStep(client, tick / playing.stepTicks(), loops, level, volume * maxVolume, at, sounds);
            }
            if (++tick >= playing.loopTicks()) {
                if (playing.plays() > 0 && loops + 1 >= playing.plays()) {
                    finished = playing;
                    stop();
                    return;
                }
                tick = 0;
                loops++;
            }
        }

        boolean isPlaying() {
            return playing != null && volume > 0;
        }

        // Stops now, notes still ringing too (a disc taken out of the jukebox).
        void cut(MinecraftClient client) {
            sounds.forEach(client.getSoundManager()::stop);
            sounds.clear();
            stop();
        }

        void stop() {
            playing = null;
            volume = 0;
        }
    }
}
