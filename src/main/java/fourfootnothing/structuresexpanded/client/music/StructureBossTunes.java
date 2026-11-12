package fourfootnothing.structuresexpanded.client.music;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaMusicPayload;
import net.minecraft.client.MinecraftClient;

import java.util.Map;

import static fourfootnothing.structuresexpanded.client.music.NoteTune.from;
import static fourfootnothing.structuresexpanded.client.music.NoteTune.of;
import static fourfootnothing.structuresexpanded.client.music.NoteTune.part;
import static fourfootnothing.structuresexpanded.client.music.NoteTune.rep;

// Structure boss music, written with NoteTune (note blocks + other game sounds). The server picks the track (CoppercaMusicPayload).
// Illager camp: a viking/pillager war tune that gets fiercer at 50% and 25% of the pair's combined health, then a march once both fall.
// Golem: a fast forge-and-villager tune, harsher below half health; once he's dead the old slow version plays once in the compound.
// Illusioner's Pupil: an icy D-minor boss theme in three rising intensities (its phases).
// Illagossa: a bouncing D-minor sea shanty on the illager airship, one step fiercer each phase.
// The Illusioner: a grand, icy E harmonic minor boss theme, a battle from the first note, three steps up; phase 4 (the arms) its own darker
// tune, phase 5 a dark-souls finale (choir, church bells, timpani, strings in threes, thunder and sonic booms) that gains a layer with every
// hand the players break (tracks past ILLUSIONER_5 = that many layers, all instruments, and the whole tune 5% louder each; it keeps its place).
public class StructureBossTunes {

    static final String KICK ="block.note_block.basedrum", SNARE = "block.note_block.snare", HAT = "block.note_block.hat",
            BASS = "block.note_block.bass", DRONE = "block.note_block.didgeridoo", FLUTE = "block.note_block.flute",
            BANJO = "block.note_block.banjo", GUITAR = "block.note_block.guitar", BELL = "block.note_block.bell",
            IRON = "block.note_block.iron_xylophone", RAID_HORN = "event.raid.horn", GOAT_HORN = "item.goat_horn.sound.0",
            HMM = "entity.villager.ambient", STOMP = "entity.iron_golem.step",
            HAMMER = "block.smithing_table.use", VILLAGE_BELL = "block.bell.use",
            CHIME = "block.note_block.chime", SNOW = "block.powder_snow.step", GLASS = "block.glass.break", CAST = "entity.evoker.cast_spell",
            HEART = "entity.warden.heartbeat", DREAM_HORN = "item.goat_horn.sound.7", BOOM = "entity.generic.explode", CHAIN = "block.chain.place";

    static final String EMPTY = ". . . . . . . . . . . . . . . .";
    static final String BACKBEAT =". . . . x . . . . . . . x . . .";

    // ---------- illager camp ----------

    // Am Am G Am F G Am Am (A dorian), note block notes: 3 = A, 1 = G, 11 = F.
    private static final int[] CAMP_ROOTS = {3, 3, 1, 3, 11, 1, 3, 3};
    private static final String CAMP_THEME =
            "3 . 3 . 6 . 8 . 10 . . . 8 . 6 .|8 . 6 . 3 . . . 1 . 3 . . . . .|1 . 1 . 5 . 8 . 13 . . . 12 . 8 .|10 . 8 . 6 . 5 . 3 . . . . . . ."
            + "|11 . 15 . 18 . . . 15 . 18 . 23 . . .|22 . 20 . 18 . 17 . 13 . . . 17 . . .|15 . 18 . 20 . 22 . 20 . 18 . 15 . 13 .|15 . . . 10 . . . 15 . . . . . . .";

    // 100-50%: war drums, galloping guitars, flute theme, a raid horn each loop.
    private static final NoteTune CAMP_1 = of(2, CAMP_ROOTS,
            part(KICK, 0.9F, "8 . . . . . 8 . 8 . . . . . . .|8 . . . . . 8 . 8 . . . 8 . 8 ."),
            part(SNARE, 0.6F, rep(BACKBEAT, 7) + "|. . . . x . . . x . x . x x x x"),
            part(HAT, 0.4F, ". . x . . . x . . . x . . . x ."),
            part(BASS, 0.85F, "r . r . R . r . r . r . R . r ."),
            part(GUITAR, 0.55F, "r . . r . . r . . . r . r . . ."),
            part(GUITAR, 0.45F, "f . . f . . f . . . f . f . . ."),
            part(DRONE, 0.45F, "r . . . . . . . . . . . . . . .|" + EMPTY),
            part(FLUTE, 0.75F, CAMP_THEME),
            part(RAID_HORN, 0.35F, "x . . . . . . . . . . . . . . .|" + rep(EMPTY, 7)));

    // 50-25%: driving 8th kicks, 16th gallop bass, theme doubled on banjo, bells, a horn every 4 bars.
    private static final NoteTune CAMP_2 = of(2, CAMP_ROOTS,
            part(KICK, 1.0F, "8 . 8 . 8 . 8 . 8 . 8 . 8 8 8 ."),
            part(SNARE, 0.65F, rep(BACKBEAT, 7) + "|. . . . x . . . x x x x x x x x"),
            part(HAT, 0.35F, ". x . x . x . x . x . x . x . x"),
            part(BASS, 0.9F, "r . r r R . r r r . r r R . r r"),
            part(GUITAR, 0.55F, "r . r . r . r . r . r . r . r ."),
            part(GUITAR, 0.45F, "f . f . f . f . f . f . f . f ."),
            part(DRONE, 0.5F, "r . . . . . . . r . . . . . . ."),
            part(FLUTE, 0.8F, CAMP_THEME),
            part(BANJO, 0.6F, CAMP_THEME),
            part(BELL, 0.25F, "R . . . . . . . . . . . . . . ."),
            part(RAID_HORN, 0.4F, "x . . . . . . . . . . . . . . .|" + rep(EMPTY, 3)));

    // Below 25%: Am Am F E Am Am Dm E (harmonic minor), relentless kicks and 16th riffs, horns everywhere.
    private static final NoteTune CAMP_3 = of(2, new int[] {3, 3, 11, 10, 3, 3, 8, 10},
            part(KICK, 1.0F, "6 . 6 . 6 . 6 . 6 . 6 . 6 6 6 6"),
            part(SNARE, 0.7F, rep(BACKBEAT, 7) + "|x . x . x . x . x x x x x x x x"),
            part(HAT, 0.3F, "x x x x x x x x x x x x x x x x"),
            part(BASS, 0.95F, "r r r r r r r r r r r r R R R R"),
            part(GUITAR, 0.5F, "r . r . r . r . r . r . r . r ."),
            part(GUITAR, 0.4F, "f . f . f . f . f . f . f . f ."),
            part(DRONE, 0.55F, "r . . . . . . . r . . . . . . ."),
            part(BANJO, 0.8F, "15 18 22 18 15 18 22 18 20 18 22 18 20 18 15 13|15 18 22 18 15 18 22 18 23 22 20 18 17 15 14 15"
                    + "|11 15 18 15 11 15 18 15 23 22 20 18 20 18 15 18|14 17 22 17 14 17 22 17 22 20 17 14 10 14 17 20"
                    + "|15 18 22 18 15 18 22 18 20 18 22 18 20 18 15 13|22 . 22 . 20 . 18 . 22 . 22 . 23 . 22 ."
                    + "|8 11 15 11 8 11 15 11 20 15 11 15 20 23 20 15|14 17 22 17 14 17 22 17 22 . 14 . 10 . . ."),
            part(FLUTE, 0.5F, CAMP_THEME),
            part(RAID_HORN, 0.45F, "x . . . . . . . . . . . . . . .|" + rep(EMPTY, 3)),
            part(GOAT_HORN, 0.3F, EMPTY + "|" + EMPTY + "|x . . . . . . . . . . . . . . .|" + EMPTY));

    // Both camp bosses beaten (inside the camp): the galloping D-minor march, flute and banjo taking turns.
    private static final String VICTORY_THEME =
            "8 . . 15 . . 20 . 18 . 16 . 15 . . .|15 . . 13 . 11 . 10 11 . 13 . 15 . . .|16 . . 15 . 13 . 11 13 . . 11 10 . 8 .|7 . . 10 . 15 . . 13 . 11 . 10 . 7 ."
            + "|8 . . 15 . . 20 . 23 . 22 . 20 . . .|16 . 15 . 13 . 11 . 10 . 8 . 4 . . .|13 . . 11 . 10 . 8 7 . . 10 . 15 . .|20 . . . 15 . . . 8 . . . . . . .";
    static final NoteTune CAMP_VICTORY = of(3, new int[] {8, 8, 4, 3, 8, 1, 3, 8},
            part(KICK, 1.0F, "x . . . . . . . x . . . . . . .|x . . . . . . . x . x . . . . ."),
            part(SNARE, 0.7F, rep(BACKBEAT, 7) + "|. . . . x . . . . . . . x x x x"),
            part(HAT, 0.5F, ". . x . . . x . . . x . . . x ."),
            part(BASS, 0.8F, "r . R R R . R R r . R R R . R R"),
            part(DRONE, 0.5F, "r . . . . . . . . . . . . . . ."),
            part(FLUTE, 0.7F, 0, VICTORY_THEME),
            part(BANJO, 0.7F, 1, VICTORY_THEME));

    // ---------- villager compound golem ----------

    // Cm Cm Ab Bb Cm Cm Ab G, note block notes: 6 = C, 2 = Ab, 4 = Bb, 1 = G.
    private static final int[] GOLEM_ROOTS = {6, 6, 2, 4, 6, 6, 2, 1};
    private static final String GOLEM_THEME =
            "6 . . . . . 9 . 13 . . . . . . .|11 . . . 9 . . . 8 . . . 6 . . .|18 . . . . . 16 . 14 . . . 13 . . .|11 . . . 13 . . . 14 . . . 16 . . ."
            + "|18 . . . . . 13 . 21 . . . 20 . 18 .|16 . . . 13 . . . 9 . . . 11 . . .|9 . . . 14 . . . 18 . . . 16 . . .|17 . . . 20 . . . 13 . . . . . . .";

    // Golem dead: the slow, heavy tune (iron golem stomps, forge hammers, a villager "hmm" choir), played once in the compound.
    static final NoteTune GOLEM_VICTORY = of(3, GOLEM_ROOTS,
            part(KICK, 1.0F, "6 . . . . . 6 . 6 . . . . . . ."),
            part(STOMP, 0.9F, ". . . . 8 . . . . . . . 8 . . ."),
            part(HAMMER, 0.35F, ". . . . . . . . . . . . . . x ."),
            part(BASS, 0.95F, "r . . . . . . r r . . . R . . ."),
            part(DRONE, 0.6F, "r . . . . . . . r . . . . . . ."),
            part(HMM, 0.55F, "r . . . . . . . . . . . . . . ."),
            part(IRON, 0.8F, GOLEM_THEME),
            part(VILLAGE_BELL, 0.4F, "x . . . . . . . . . . . . . . .|" + rep(EMPTY, 7))).once();

    // Above half: a steady march. Kick on every beat, golem stomps on 2 and 4, one bass line, the theme alone on iron xylophone,
    // the village bell every 2 bars.
    private static final NoteTune GOLEM_1 = of(2, GOLEM_ROOTS,
            part(KICK, 1.0F, "6 . . . 6 . . . 6 . . . 6 . . ."),
            part(STOMP, 0.9F, ". . . . 8 . . . . . . . 8 . . ."),
            part(BASS, 0.9F, "r . . . r . . . r . r . r . . ."),
            part(DRONE, 0.5F, "r . . . . . . . . . . . . . . ."),
            part(IRON, 0.85F, GOLEM_THEME),
            part(VILLAGE_BELL, 0.35F, "x . . . . . . . . . . . . . . .|" + EMPTY));

    // Below half: Cm Cm Ab G Cm Cm Fm G (harmonic). Same theme over 8th kicks, a snare backbeat with a fill every 8 bars,
    // a driving 8th bass, a forge hammer every half bar and the alarm bell twice a bar.
    private static final NoteTune GOLEM_2 = of(2, new int[] {6, 6, 2, 1, 6, 6, 11, 1},
            part(KICK, 1.0F, "6 . 6 . 6 . 6 . 6 . 6 . 6 . 6 ."),
            part(STOMP, 0.9F, ". . . . 8 . . . . . . . 8 . . ."),
            part(SNARE, 0.5F, rep(BACKBEAT, 7) + "|. . . . x . . . x . x . x x x x"),
            part(BASS, 1.0F, "r . r . r . r . r . r . R . r ."),
            part(DRONE, 0.55F, "r . . . . . . . r . . . . . . ."),
            part(HAMMER, 0.4F, "x . . . . . . . x . . . . . . ."),
            part(IRON, 0.9F, GOLEM_THEME),
            part(VILLAGE_BELL, 0.45F, "x . . . . . . . x . . . . . . ."));

    // ---------- snow tower: the Illusioner's Pupil ----------

    // Dm Dm Bb C Dm Dm Gm A (D harmonic minor), note block notes: 8 = D, 4 = Bb, 6 = C, 1 = G, 3 = A.
    private static final int[] PUPIL_ROOTS = {8, 8, 4, 6, 8, 8, 1, 3};
    // A slow, wide-leaping melody over the chase, like an Elden Ring boss theme.
    private static final String PUPIL_THEME =
            "20 . . . . . . . 15 . . . 20 . 22 .|23 . . . . . 22 . 20 . . . 15 . . .|16 . . . . . 20 . 23 . . . 22 . 20 .|18 . . . . . . . 22 . . . 18 . 15 ."
            + "|20 . . . 22 . . . 23 . . . 22 . 20 .|22 . . . . . 20 . 16 . . . 15 . . .|13 . . . 16 . . . 20 . . . 18 . 16 .|15 . . . 19 . . . 22 . . . 19 . . .";

    // Phase 1: war drums and a 3-3-2 bass, icy chime arpeggios, the theme on iron xylophone and flute, powder snow shakers,
    // a horn every 2 bars, shattering glass every 4.
    private static final NoteTune PUPIL_1 = of(2, PUPIL_ROOTS,
            part(KICK, 1.0F, "8 . . . . . 8 . 8 . . . . . . .|8 . . . . . 8 . 8 . . . 8 . 8 ."),
            part(SNARE, 0.5F, rep(". . . . x . . . . . . . x . . .", 7) + "|. . . . x . . . x . x . x x x x"),
            part(SNOW, 0.35F, ". . x . . . x . . . x . . . x ."),
            part(BASS, 0.9F, "r . . r . . r . r . . r . . r ."),
            part(DRONE, 0.5F, "r . . . . . . . . . . . . . . ."),
            part(CHIME, 0.45F, "r . f . R . f . r . f . R . f ."),
            part(IRON, 0.75F, PUPIL_THEME),
            part(FLUTE, 0.45F, PUPIL_THEME),
            part(BELL, 0.3F, "R . . . . . . . . . . . . . . ."),
            part(GOAT_HORN, 0.3F, "r . . . . . . . . . . . . . . .|" + EMPTY),
            part(CAST, 0.3F, ". . . . . . . . x . . . . . . .|" + EMPTY),
            part(GLASS, 0.3F, rep(EMPTY, 3) + "|x . . . . . . . . . . . . . . ."));

    // Phase 2: 8th kicks, 16th shakers and chimes, a galloping bass, guitar power pulses, horns twice a bar.
    private static final NoteTune PUPIL_2 = of(2, PUPIL_ROOTS,
            part(KICK, 1.0F, "8 . 8 . 8 . 8 . 8 . 8 . 8 8 8 ."),
            part(SNARE, 0.65F, rep(BACKBEAT, 7) + "|. . . . x . . . x x x x x x x x"),
            part(SNOW, 0.35F, "x x x x x x x x x x x x x x x x"),
            part(BASS, 0.95F, "r . r r R . r r r . r r R . r r"),
            part(BASS, 0.5F, "f . . . f . . . f . . . f . . ."),
            part(DRONE, 0.55F, "r . . . . . . . r . . . . . . ."),
            part(GUITAR, 0.45F, "r . . r . . r . r . . r . . r ."),
            part(GUITAR, 0.35F, "f . . f . . f . f . . f . . f ."),
            part(CHIME, 0.5F, "r f R f r f R f r f R f r f R f"),
            part(IRON, 0.8F, PUPIL_THEME),
            part(FLUTE, 0.55F, PUPIL_THEME),
            part(BELL, 0.3F, "R . . . R . . . R . . . R . . ."),
            part(GOAT_HORN, 0.35F, "r . . . . . . . r . . . . . . ."),
            part(CAST, 0.35F, ". . . . . . . . x . . . . . . ."),
            part(GLASS, 0.35F, "x . . . . . . . . . . . . . . .|" + EMPTY));

    // Phase 3: Dm Dm Bb A Gm Gm Bb A, relentless 16ths, a frantic xylophone line under the theme, the warden's heartbeat,
    // horns on every beat and a deep boom every 4 bars.
    private static final NoteTune PUPIL_3 = of(2, new int[] {8, 8, 4, 3, 1, 1, 4, 3},
            part(KICK, 1.0F, "8 . 8 8 8 . 8 8 8 . 8 8 8 8 8 8"),
            part(SNARE, 0.7F, rep("x . . . x . . . x . . . x . x .", 7) + "|x x x x x x x x x x x x x x x x"),
            part(SNOW, 0.3F, "x x x x x x x x x x x x x x x x"),
            part(HEART, 0.6F, "x . . x . . . . x . . x . . . ."),
            part(BASS, 1.0F, "r r r r r r r r r r r r R R R R"),
            part(GUITAR, 0.5F, "r . r . r . r . r . r . r . r ."),
            part(GUITAR, 0.4F, "f . f . f . f . f . f . f . f ."),
            part(DRONE, 0.6F, "r . . . . . . . r . . . . . . ."),
            part(CHIME, 0.55F, "r f R f r f R f r f R f r f R f"),
            part(IRON, 0.7F, "20 23 20 15 20 23 20 15 22 20 23 22 20 19 20 15|20 23 20 15 20 23 20 15 23 22 20 19 20 22 23 22"
                    + "|16 20 23 20 16 20 23 20 16 20 23 22 20 18 16 15|15 19 22 19 15 19 22 19 22 . 19 . 15 . 19 ."
                    + "|13 16 20 16 13 16 20 16 18 16 13 16 18 20 22 20|13 16 20 16 13 16 20 16 23 22 20 18 16 15 13 15"
                    + "|16 20 23 20 16 20 23 20 22 20 18 16 15 16 18 20|15 19 22 19 22 19 15 19 22 . 22 . 19 . 15 ."),
            part(FLUTE, 0.65F, "20 . . . . . . . 15 . . . 20 . 22 .|23 . . . . . 22 . 20 . . . 15 . . ."
                    + "|16 . . . . . 20 . 23 . . . 22 . 20 .|19 . . . . . . . 22 . . . 19 . 15 ."
                    + "|13 . . . 16 . . . 20 . . . 18 . 16 .|20 . . . . . 18 . 16 . . . 13 . . ."
                    + "|16 . . . 20 . . . 23 . . . 22 . 20 .|19 . . . 22 . . . 15 . . . . . . ."),
            part(BELL, 0.35F, "R . R . R . R . R . R . R . R ."),
            part(GOAT_HORN, 0.4F, "r . . . r . . . r . . . r . . ."),
            part(DREAM_HORN, 0.3F, "r . . . . . . . . . . . . . . ."),
            part(GLASS, 0.4F, "x . . . . . . . x . . . . . . ."),
            part(BOOM, 0.25F, "0 . . . . . . . . . . . . . . .|" + rep(EMPTY, 3)));

    // ---------- illager airship: Illagossa ----------

    // Dm Dm Bb C Dm Gm A Dm, note block notes: 8 = D, 4 = Bb, 6 = C, 1 = G, 3 = A.
    private static final int[] SHANTY_ROOTS = {8, 8, 4, 6, 8, 1, 3, 8};
    // A dotted shanty tune (long-short "x . . x" steps), the A bar's C# and F giving it its pirate bite.
    private static final String SHANTY_THEME =
            "15 . . 15 20 . . . 20 . 22 . 23 . 20 .|22 . . 20 18 . 16 . 15 . . . . . . .|16 . . 16 20 . . . 23 . . . 20 . 16 .|18 . . 18 22 . . . 20 . 18 . 16 . 13 ."
            + "|15 . . 15 20 . . . 20 . 22 . 23 . 20 .|20 . . 20 16 . . . 13 . 16 . 20 . 22 .|23 . . 22 19 . . . 22 . . . 19 . 15 .|20 . . . 15 . . . 8 . . . . . . .";
    // The same rhythm a third (or sixth) below, for the later phases.
    private static final String SHANTY_HARMONY =
            "11 . . 11 15 . . . 15 . 18 . 20 . 15 .|18 . . 16 15 . 13 . 11 . . . . . . .|11 . . 11 16 . . . 20 . . . 16 . 11 .|15 . . 15 18 . . . 16 . 15 . 13 . 10 ."
            + "|11 . . 11 15 . . . 15 . 18 . 20 . 15 .|16 . . 16 13 . . . 8 . 13 . 16 . 18 .|20 . . 19 15 . . . 19 . . . 15 . 10 .|15 . . . 11 . . . 3 . . . . . . .";
    private static final String OFFBEAT = ". . R . . . R . . . R . . . R .";

    // Phase 1: a light deck shanty. Oom-pah bass, guitar chops on the off-beats, the tune on flute, the ship's bell once a loop.
    private static final NoteTune ILLAGOSSA_1 = of(2, SHANTY_ROOTS,
            part(KICK, 0.9F, "6 . . . . . . . 6 . . . . . . ."),
            part(BASS, 0.85F, "r . . . f . . . r . . . f . . ."),
            part(GUITAR, 0.4F, OFFBEAT),
            part(DRONE, 0.35F, "r . . . . . . . . . . . . . . ."),
            part(FLUTE, 0.75F, SHANTY_THEME),
            part(VILLAGE_BELL, 0.3F, "x . . . . . . . . . . . . . . .|" + rep(EMPTY, 7)));

    // Phase 2: four on the floor and a snare backbeat, a bouncing bass, banjo joins the flute, rattling chains, a horn every 4 bars.
    private static final NoteTune ILLAGOSSA_2 = of(2, SHANTY_ROOTS,
            part(KICK, 1.0F, "6 . . . 6 . . . 6 . . . 6 . . ."),
            part(SNARE, 0.5F, rep(BACKBEAT, 7) + "|. . . . x . . . x . x . x x x x"),
            part(CHAIN, 0.2F, ". . . x . . . x . . . x . . . x"),
            part(BASS, 0.9F, "r . . r f . . . r . . r f . . ."),
            part(GUITAR, 0.45F, OFFBEAT),
            part(GUITAR, 0.35F, ". . f . . . f . . . f . . . f ."),
            part(DRONE, 0.4F, "r . . . . . . . . . . . . . . ."),
            part(FLUTE, 0.75F, SHANTY_THEME),
            part(BANJO, 0.5F, SHANTY_THEME),
            part(GOAT_HORN, 0.3F, "r . . . . . . . . . . . . . . .|" + rep(EMPTY, 3)),
            part(VILLAGE_BELL, 0.3F, "x . . . . . . . . . . . . . . .|" + rep(EMPTY, 3)));

    // Phase 3: galloping kicks and bass, shakers, the harmony on banjo under flute and bell, horns every 2 bars, a cannon every 4.
    private static final NoteTune ILLAGOSSA_3 = of(2, SHANTY_ROOTS,
            part(KICK, 1.0F, "6 . 6 . 6 . 6 . 6 . 6 . 6 6 6 ."),
            part(SNARE, 0.6F, rep(BACKBEAT, 7) + "|. . . . x . . . x x x x x x x x"),
            part(HAT, 0.3F, ". x . x . x . x . x . x . x . x"),
            part(CHAIN, 0.2F, ". . . x . . . x . . . x . . . x"),
            part(BASS, 0.95F, "r . r r f . r r r . r r f . r r"),
            part(GUITAR, 0.45F, OFFBEAT),
            part(GUITAR, 0.35F, ". . f . . . f . . . f . . . f ."),
            part(DRONE, 0.5F, "r . . . . . . . r . . . . . . ."),
            part(FLUTE, 0.8F, SHANTY_THEME),
            part(BELL, 0.25F, SHANTY_THEME),
            part(BANJO, 0.55F, SHANTY_HARMONY),
            part(GOAT_HORN, 0.35F, "r . . . . . . . . . . . . . . .|" + EMPTY),
            part(BOOM, 0.2F, "0 . . . . . . . . . . . . . . .|" + rep(EMPTY, 3)));

    // Below 25%: everything at once. Driving 16ths on drums, bass and banjo arpeggios, the tune on flute + bell over the
    // harmony on iron xylophone, a horn every 2 beats, the raid horn and the alarm bell, cannons every 2 bars.
    private static final NoteTune ILLAGOSSA_4 = of(2, SHANTY_ROOTS,
            part(KICK, 1.0F, "6 . 6 6 6 . 6 6 6 . 6 6 6 6 6 6"),
            part(SNARE, 0.7F, rep("x . . . x . . . x . . . x . x .", 7) + "|x x x x x x x x x x x x x x x x"),
            part(HAT, 0.3F, "x x x x x x x x x x x x x x x x"),
            part(CHAIN, 0.2F, ". . . x . . . x . . . x . . . x"),
            part(BASS, 1.0F, "r r r r f f f f r r r r f f f f"),
            part(GUITAR, 0.5F, "R . R . R . R . R . R . R . R ."),
            part(BANJO, 0.6F, "r f R f r f R f r f R f r f R f"),
            part(DRONE, 0.6F, "r . . . . . . . r . . . . . . ."),
            part(FLUTE, 0.8F, SHANTY_THEME),
            part(BELL, 0.35F, SHANTY_THEME),
            part(IRON, 0.5F, SHANTY_HARMONY),
            part(GOAT_HORN, 0.4F, "r . . . . . . . r . . . . . . ."),
            part(RAID_HORN, 0.35F, "x . . . . . . . . . . . . . . .|" + rep(EMPTY, 3)),
            part(VILLAGE_BELL, 0.3F, "x . . . x . . . . . . . . . . ."),
            part(BOOM, 0.3F, "0 . . . . . . . . . . . . . . .|" + EMPTY));

    // ---------- ice spire: The Illusioner ----------

    // Em Em C B Em Em Am B (E harmonic minor), note block notes: 10 = E, 6 = C, 5 = B, 3 = A; D# (9 / 21) is the leading note.
    private static final int[] SPIRE_ROOTS = {10, 10, 6, 5, 10, 10, 3, 5};
    private static final String THUNDER = "item.trident.thunder", ANVIL = "block.anvil.land", CHOIR = "entity.evoker.prepare_wololo",
            GROWL = "entity.ender_dragon.growl", SONIC = "entity.warden.sonic_boom", CRASH = "entity.zombie.attack_iron_door";
    // A slow, leaping theme with long held notes, like a cathedral boss.
    private static final String SPIRE_THEME =
            "22 . . . . . . . 17 . . . 22 . 24 .|21 . . . . . 22 . 18 . . . 17 . . .|18 . . . . . 17 . 13 . . . 18 . 22 .|21 . . . . . . . 17 . 15 . 12 . . ."
            + "|10 . . . 13 . . . 17 . . . 22 . . .|24 . . . 22 . 21 . 22 . . . 17 . . .|15 . . . 18 . . . 22 . . . 18 . 17 .|21 . . . . . 17 . 12 . . . 9 . . .";
    // Chord tones moving under it.
    private static final String SPIRE_HARMONY =
            "17 . . . . . . . 13 . . . 17 . 17 .|17 . . . . . 17 . 13 . . . 10 . . .|13 . . . . . 13 . 10 . . . 13 . 18 .|17 . . . . . . . 12 . 9 . 9 . . ."
            + "|5 . . . 10 . . . 13 . . . 17 . . .|17 . . . 17 . 17 . 17 . . . 13 . . .|10 . . . 15 . . . 18 . . . 15 . 13 .|17 . . . . . 12 . 9 . . . 5 . . .";
    // A frantic 16th-note line round the chords.
    private static final String SPIRE_RUN =
            "22 17 13 17 22 17 13 17 24 22 21 22 17 13 10 13|22 17 13 17 22 17 13 17 21 22 24 22 21 17 13 17"
            + "|18 13 10 13 18 13 10 13 22 18 17 18 13 10 6 10|21 17 12 17 21 17 12 17 24 21 17 12 21 . 17 ."
            + "|10 13 17 22 17 13 10 13 17 22 24 22 17 13 10 13|22 24 22 21 22 17 13 17 22 . 21 . 17 . 13 ."
            + "|15 18 22 18 15 18 22 18 22 24 22 18 15 18 22 18|21 17 12 9 12 17 21 24 21 . 17 . 12 . 9 .";
    // The run again in 8ths, an octave down, for the bass instruments.
    private static final String SPIRE_GALLOP = "r r R r f r R r r r R r f r R R";
    private static final String SPIRE_FILL = "x . x . x . x x x x x x x x x x";

    // Phase 1: already a battle. Gallop kicks and a snare backbeat, a driving bass, guitars, chime arpeggios, the theme on iron xylophone,
    // flute and bell, anvil hits on the backbeat, a horn every bar, the evoker choir every 2, thunder every 4.
    private static final NoteTune ILLUSIONER_1 = of(2, SPIRE_ROOTS,
            part(KICK, 1.0F, "8 . 8 . 8 . 8 8 8 . 8 . 8 8 8 ."),
            part(SNARE, 0.7F, rep(BACKBEAT, 3) + "|" + SPIRE_FILL),
            part(SNOW, 0.4F, "x x x x x x x x x x x x x x x x"),
            part(ANVIL, 0.07F, ". . . . 14 . . . . . . . 14 . . ."),
            part(BASS, 1.0F, SPIRE_GALLOP),
            part(GUITAR, 0.5F, "r . r r . r r . r . r r . r r ."),
            part(DRONE, 0.6F, "r . . . . . . . r . . . . . . ."),
            part(CHIME, 0.55F, "r f R f r f R f r f R f r f R f"),
            part(IRON, 0.9F, SPIRE_THEME),
            part(FLUTE, 0.7F, SPIRE_THEME),
            part(BELL, 0.4F, SPIRE_THEME),
            part(GOAT_HORN, 0.45F, "r . . . . . . . . . . . . . . ."),
            part(CHOIR, 0.35F, "8 . . . . . . . . . . . . . . .|" + EMPTY),
            part(GLASS, 0.4F, "x . . . . . . . x . . . . . . ."),
            part(THUNDER, 0.3F, "x . . . . . . . . . . . . . . .|" + rep(EMPTY, 3)));

    // Phase 2: relentless 16th kicks and shakers, snare rolls, two runs, the harmony on banjo, the heartbeat, horns twice a bar,
    // anvils on every beat, a crash every bar, thunder every 2.
    private static final NoteTune ILLUSIONER_2 = of(2, SPIRE_ROOTS,
            part(KICK, 1.0F, "8 . 8 8 8 . 8 8 8 . 8 8 8 8 8 8"),
            part(SNARE, 0.8F, rep("x . . . x . . x x . . . x . x .", 3) + "|x x x x x x x x x x x x x x x x"),
            part(HAT, 0.35F, "x x x x x x x x x x x x x x x x"),
            part(SNOW, 0.4F, "x x x x x x x x x x x x x x x x"),
            part(HEART, 0.7F, "x . . x . . . . x . . x . . . ."),
            part(ANVIL, 0.08F, ". . . . 14 . . . . . . . 14 . . ."),
            part(CRASH, 0.25F, "x . . . . . . . . . . . . . . ."),
            part(BASS, 1.0F, "r r r r r r r r R R R R r r r r"),
            part(GUITAR, 0.6F, "r r r r r r r r r r r r r r r r"),
            part(GUITAR, 0.45F, "f . f . f . f . f . f . f . f ."),
            part(DRONE, 0.7F, "r . . . r . . . r . . . r . . ."),
            part(IRON, 0.8F, SPIRE_RUN),
            part(CHIME, 0.5F, SPIRE_RUN),
            part(FLUTE, 0.85F, SPIRE_THEME),
            part(BELL, 0.5F, SPIRE_THEME),
            part(BANJO, 0.6F, SPIRE_HARMONY),
            part(GOAT_HORN, 0.5F, "r . . . . . . . r . . . . . . ."),
            part(CHOIR, 0.4F, "8 . . . . . . . . . . . . . . ."),
            part(GLASS, 0.45F, "x . . . x . . . x . . . x . . ."),
            part(THUNDER, 0.35F, "x . . . . . . . . . . . . . . .|" + EMPTY),
            part(BOOM, 0.35F, "0 . . . . . . . 0 . . . . . . ."));

    // Phase 3: double-kick 16ths, snare 16ths every other bar, everything in octaves, horns and choir on every beat, the dragon growls
    // every 4 bars.
    private static final NoteTune ILLUSIONER_3 = of(2, SPIRE_ROOTS,
            part(KICK, 1.0F, "8 8 8 8 8 8 8 8 8 8 8 8 8 8 8 8"),
            part(SNARE, 0.85F, "x . x x x . x x x . x x x x x x|x x x x x x x x x x x x x x x x"),
            part(HAT, 0.4F, "x x x x x x x x x x x x x x x x"),
            part(SNOW, 0.4F, "x x x x x x x x x x x x x x x x"),
            part(HEART, 0.8F, "x . x . . . . . x . x . . . . ."),
            part(ANVIL, 0.09F, ". . . . 14 . . . . . . . 14 . . ."),
            part(CRASH, 0.3F, "x . . . . . . . x . . . . . . ."),
            part(BASS, 1.0F, "r r r r R R R R r r r r R R R R"),
            part(BASS, 0.7F, "f f f f f f f f f f f f f f f f"),
            part(GUITAR, 0.65F, "r r r r r r r r r r r r r r r r"),
            part(GUITAR, 0.55F, "f f f f f f f f f f f f f f f f"),
            part(DRONE, 0.8F, "r . . . r . . . r . . . r . . ."),
            part(IRON, 0.85F, SPIRE_RUN),
            part(CHIME, 0.6F, SPIRE_RUN),
            part(FLUTE, 0.9F, SPIRE_THEME),
            part(BELL, 0.6F, SPIRE_THEME),
            part(BANJO, 0.7F, SPIRE_HARMONY),
            part(GOAT_HORN, 0.55F, "r . . . r . . . r . . . r . . ."),
            part(CHOIR, 0.45F, "8 . . . . . . . 8 . . . . . . ."),
            part(GROWL, 0.25F, "x . . . . . . . . . . . . . . .|" + rep(EMPTY, 3)),
            part(GLASS, 0.5F, "x . x . x . x . x . x . x . x ."),
            part(THUNDER, 0.4F, "x . . . . . . . . . . . . . . ."),
            part(BOOM, 0.4F, "0 . . . 0 . . . 0 . . . 0 . . ."));

    // Phase 4: the arms, a new and darker step. Am Am F F C C B B, half-time stomps over a double-kick carpet, the arms' own theme
    // on goat horns, iron and flute, choir chords on every beat, crashes and thunder on every half bar, a sonic boom every 2 bars.
    private static final String ARMS_THEME =
            "15 . . . 18 . . . 22 . . . 20 . 18 .|17 . . . . . . . 15 . . . . . . .|23 . . . 22 . . . 18 . . . 15 . . .|17 . . . 18 . 17 . 15 . . . 11 . . ."
            + "|18 . . . 22 . . . 13 . . . 18 . . .|20 . . . 18 . . . 17 . 15 . 13 . . .|21 . . . . . . . 17 . . . 21 . 24 .|24 . . . 21 . . . 17 . . . 9 . . .";
    private static final NoteTune ILLUSIONER_4 = of(2, new int[] {3, 3, 11, 11, 6, 6, 5, 5},
            part(KICK, 1.0F, "4 . . . . . . . 4 . 4 . . . . ."),
            part(KICK, 0.65F, "8 8 8 8 8 8 8 8 8 8 8 8 8 8 8 8"),
            part(SNARE, 1.0F, ". . . . . . . . x . . . . . . .|. . . . . . . . x . . . x x x x"),
            part(SNARE, 0.45F, ". . x . . x . . . . x . . x . x"),
            part(HAT, 0.45F, "x x x x x x x x x x x x x x x x"),
            part(HEART, 0.9F, "x . x . . . . . x . x . . . . ."),
            part(ANVIL, 0.11F, ". . . . 14 . . . . . . . 14 . . ."),
            part(CRASH, 0.45F, "x . . . . . . . x . . . . . . ."),
            part(BASS, 1.0F, "r . . r r . . r r . . r r . r r"),
            part(BASS, 0.8F, "f . . f f . . f f . . f f . f f"),
            part(GUITAR, 0.7F, "r r r r r r r r r r r r r r r r"),
            part(DRONE, 1.0F, "r . . . . . . . r . . . . . . ."),
            part(GOAT_HORN, 0.5F, ARMS_THEME),
            part(IRON, 0.95F, ARMS_THEME),
            part(FLUTE, 0.9F, ARMS_THEME),
            part(BELL, 0.55F, ARMS_THEME),
            part(CHIME, 0.6F, "r f R f r f R f r f R f r f R f"),
            part(BANJO, 0.5F, "R . f . R . f . R . f . R . f ."),
            part(CHOIR, 0.55F, "r . . . r . . . r . . . r . . ."),
            part(RAID_HORN, 0.5F, "x . . . . . . . . . . . . . . .|" + EMPTY),
            part(SONIC, 0.35F, "x . . . . . . . . . . . . . . .|" + EMPTY),
            part(GROWL, 0.3F, rep(EMPTY, 3) + "|x . . . . . . . . . . . . . . ."),
            part("entity.elder_guardian.curse", 0.25F, EMPTY + "|x . . . . . . . . . . . . . . ."),
            part(GLASS, 0.6F, "x . . x . . x . x . . x . . x ."),
            part(THUNDER, 0.5F, "x . . . . . . . x . . . . . . ."),
            part(BOOM, 0.55F, "0 . . . . . . . 0 . . . . . . ."));

    // Phase 5: the last stand, a dark-souls finale. Em F Em C Am F B B (the F is E phrygian's flat second), a slow theme on flute, iron,
    // bell and the dream horn, choir chords, church bells tolling, timpani on the chords, strings sawing in threes against the beat,
    // brass stabs, and thunder, sonic booms and dragon growls over everything.
    private static final String FINALE_THEME =
            "22 . . . . . . . . . . . 23 . 22 .|23 . . . . . . . 18 . . . 15 . . .|17 . . . . . 13 . 10 . . . 13 . 17 .|18 . . . . . . . 22 . . . 20 . 18 ."
            + "|15 . . . . . 18 . 22 . . . 23 . 22 .|23 . . . . . 22 . 18 . . . 15 . . .|21 . . . . . . . 17 . . . 21 . 24 .|21 . . . . . . . 17 . . . 9 . . .";
    private static final NoteTune ILLUSIONER_5 = of(2, new int[] {10, 11, 10, 6, 3, 11, 5, 5},
            part(KICK, 1.0F, "r . . . . . r . r . . . r r r r"),
            part(KICK, 0.6F, "8 8 8 8 8 8 8 8 8 8 8 8 8 8 8 8"),
            part(SNARE, 1.0F, "x . . x x . x . x . . x x . x x|x . . x x . x . x x x x x x x x"),
            part(HAT, 0.5F, "x x x x x x x x x x x x x x x x"),
            part(HEART, 1.0F, "x . . . x . . . x . . . x . . ."),
            part(ANVIL, 0.12F, ". . . . 14 . . . . . . . 14 . . ."),
            part(CRASH, 0.5F, "x . . . x . . . x . . . x . . ."),
            part(BASS, 1.0F, "r . r r r . r r r . r r r r r r"),
            part(BASS, 0.9F, "f . f f f . f f f . f f f f f f"),
            part(DRONE, 1.0F, "r . . . . . . . r . . . . . . ."),
            part(GUITAR, 0.8F, "r f R r f R r f R r f R r f R f"),
            part(BANJO, 0.7F, "R r f R r f R r f R r f R r f R"),
            part(CHIME, 0.6F, "R f r f R f r f R f r f R f r f"),
            part(VILLAGE_BELL, 0.5F, "r . . . . . . . r . . . . . . ."),
            part(CHOIR, 0.7F, "r . . . . . . . f . . . . . . ."),
            part(CHOIR, 0.5F, "R . . . . . . . R . . . . . . ."),
            part(FLUTE, 1.0F, FINALE_THEME),
            part(IRON, 1.0F, FINALE_THEME),
            part(BELL, 0.8F, FINALE_THEME),
            part(DREAM_HORN, 0.6F, FINALE_THEME),
            part(GOAT_HORN, 0.75F, "r . . r . . r . . . r . . r . ."),
            part(RAID_HORN, 0.55F, "x . . . . . . . . . . . . . . ."),
            part("entity.elder_guardian.curse", 0.3F, "x . . . . . . . . . . . . . . .|" + EMPTY),
            part(SONIC, 0.4F, "x . . . . . . . . . . . . . . ."),
            part(GROWL, 0.4F, EMPTY + "|x . . . . . . . . . . . . . . ."),
            part(CAST, 0.5F, ". . x . . . x . . . x . . . x ."),
            part(GLASS, 0.6F, "x . . x . . x . x . . x . . x ."),
            part(THUNDER, 0.6F, "x . . . . . . . x . . . . . . ."),
            part(BOOM, 0.6F, "0 . . . 0 . . . 0 . . . 0 . . ."),
            // one more layer per hand broken (1-10)
            from(1, part(KICK, 0.9F, "r r r r r r r r r r r r r r r r")),
            from(2, part(SNARE, 0.7F, "x x x x x x x x x x x x x x x x")),
            from(3, part(BASS, 1.0F, "R r R r R r R r R r R r R R R R")),
            from(4, part(BANJO, 0.9F, FINALE_THEME)),
            from(5, part(GUITAR, 0.9F, "R f r f R f r f R f r f R f r f")),
            from(6, part(RAID_HORN, 0.6F, ". . . . . . . . x . . . . . . .")),
            from(7, part("block.note_block.pling", 0.9F, FINALE_THEME)),
            from(8, part(CHOIR, 0.8F, "R . . . f . . . R . . . f . . .")),
            from(9, part("block.note_block.bit", 0.8F, "R f R f R f R f R f R f R f R f")),
            from(10, part(HAT, 0.9F, "x x x x x x x x x x x x x x x x")));

    private static final Map<Integer, NoteTune> TRACKS = Map.ofEntries(
            Map.entry(CoppercaMusicPayload.CAMP_1, CAMP_1), Map.entry(CoppercaMusicPayload.CAMP_2, CAMP_2), Map.entry(CoppercaMusicPayload.CAMP_3, CAMP_3),
            Map.entry(CoppercaMusicPayload.CAMP_VICTORY, CAMP_VICTORY),
            Map.entry(CoppercaMusicPayload.GOLEM_1, GOLEM_1), Map.entry(CoppercaMusicPayload.GOLEM_2, GOLEM_2),
            Map.entry(CoppercaMusicPayload.GOLEM_VICTORY, GOLEM_VICTORY),
            Map.entry(CoppercaMusicPayload.PUPIL_1, PUPIL_1), Map.entry(CoppercaMusicPayload.PUPIL_2, PUPIL_2), Map.entry(CoppercaMusicPayload.PUPIL_3, PUPIL_3),
            Map.entry(CoppercaMusicPayload.ILLAGOSSA_1, ILLAGOSSA_1), Map.entry(CoppercaMusicPayload.ILLAGOSSA_2, ILLAGOSSA_2),
            Map.entry(CoppercaMusicPayload.ILLAGOSSA_3, ILLAGOSSA_3), Map.entry(CoppercaMusicPayload.ILLAGOSSA_4, ILLAGOSSA_4),
            Map.entry(CoppercaMusicPayload.ILLUSIONER_1, ILLUSIONER_1), Map.entry(CoppercaMusicPayload.ILLUSIONER_2, ILLUSIONER_2),
            Map.entry(CoppercaMusicPayload.ILLUSIONER_3, ILLUSIONER_3), Map.entry(CoppercaMusicPayload.ILLUSIONER_4, ILLUSIONER_4),
            Map.entry(CoppercaMusicPayload.ILLUSIONER_5, ILLUSIONER_5));

    private static final NoteTune.Player PLAYER = new NoteTune.Player();
    private static final float LOUDER = 0.05F; // the whole tune, per hand broken

    // Called at client start so a badly written pattern fails right away, not mid-fight.
    static void load() {
    }

    static void tick(MinecraftClient client, int track, float maxVolume) {
        PLAYER.level = Math.max(0, track - CoppercaMusicPayload.ILLUSIONER_5); // phase 5: hands broken
        PLAYER.tick(client, TRACKS.get(Math.min(track, CoppercaMusicPayload.ILLUSIONER_5)), maxVolume * (1 + LOUDER * PLAYER.level));
    }

    static boolean isPlaying() {
        return PLAYER.isPlaying();
    }

    static void stop() {
        PLAYER.stop();
    }
}
