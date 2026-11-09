package fourfootnothing.structuresexpanded.client.music;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaMusicPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// Plays and fades the Copperca music and the structure boss tunes; the server only says which track should be on (CoppercaMusicPayload).
public class CoppercaMusicClient {

    private static final Logger LOGGER = LoggerFactory.getLogger("structuresexpanded-music");
    private static final SoundEvent TEMPLE_MUSIC = SoundEvent.of(Identifier.of("structuresexpanded", "music.copper_temple"));
    private static final SoundEvent BOSS_MUSIC = SoundEvent.of(Identifier.of("structuresexpanded", "music.copperca_boss"));
    private static final SoundEvent PIG_MUSIC = SoundEvent.of(Identifier.ofVanilla("music_disc.pigstep")); // nether cage fight
    private static final SoundEvent TEARS_MUSIC = SoundEvent.of(Identifier.ofVanilla("music_disc.tears")); // cleared ice spire
    private static final float FADE_IN_SECONDS = 2.0F;
    private static final float FADE_OUT_SECONDS = 3.0F;
    private static final float MUSIC_VOLUME = 0.6F; // below 1 so his sound effects are easier to hear

    private static int bossState = CoppercaMusicPayload.OFF;
    private static int templeState = CoppercaMusicPayload.OFF;
    private static int structureTrack = CoppercaMusicPayload.NONE;
    private static int pigState = CoppercaMusicPayload.OFF;
    private static int tearsState = CoppercaMusicPayload.OFF;
    private static FadingMusic temple;
    private static FadingMusic boss;
    private static FadingMusic pig;
    private static FadingMusic tears;

    public static void init() {
        StructureBossTunes.load();
        ClientPlayNetworking.registerGlobalReceiver(CoppercaMusicPayload.ID, (payload, context) -> context.client().execute(() -> {
            bossState = payload.boss();
            templeState = payload.temple();
            structureTrack = payload.structure();
            pigState = payload.pig();
            tearsState = payload.tears();
            LOGGER.debug("Copperca music state -> boss {} temple {}", bossState, templeState);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(CoppercaMusicClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(CoppercaMusicClient::stopAll));
    }

    private static void tick(MinecraftClient client) {
        if (client.world == null) {
            return;
        }
        float bossTarget = target(bossState);
        float pigTarget = target(pigState);
        float tearsTarget = target(tearsState);
        // Temple music goes silent (keeping its place) while the boss music plays or the player is outside.
        float templeTarget = templeState == CoppercaMusicPayload.OFF ? -1.0F
                : templeState == CoppercaMusicPayload.ON && bossState != CoppercaMusicPayload.ON ? 1.0F : 0.0F;
        boss = update(client, boss, BOSS_MUSIC, bossTarget, true);
        temple = update(client, temple, TEMPLE_MUSIC, templeTarget, true);
        pig = update(client, pig, PIG_MUSIC, pigTarget, true);
        tears = update(client, tears, TEARS_MUSIC, tearsTarget, false); // once per visit to the spire
        if (!client.isPaused()) { // the tune is played note by note, so it holds its place on the pause menu
            StructureBossTunes.tick(client, structureTrack, MUSIC_VOLUME);
        }
        if (bossTarget > 0 || templeTarget > 0 || pigTarget > 0 || tearsTarget > 0 || StructureBossTunes.isPlaying()) { // keep vanilla music quiet while ours is audible
            client.getSoundManager().stopSounds(null, SoundCategory.MUSIC);
        }
    }

    private static float target(int state) {
        return state == CoppercaMusicPayload.ON ? 1.0F : state == CoppercaMusicPayload.SILENT ? 0.0F : -1.0F;
    }

    // target: 1 = full volume, 0 = silent but keep playing, negative = fade out and stop. A song that doesn't repeat stays (finished) until
    // its target goes negative, so it only starts again after that.
    private static FadingMusic update(MinecraftClient client, FadingMusic music, SoundEvent sound, float target, boolean repeat) {
        if (music != null && (music.isDone() || target < 0 && !client.getSoundManager().isPlaying(music))) {
            music = null;
        }
        if (target < 0) {
            if (music != null) {
                music.fadeOutAndStop();
            }
            return music;
        }
        if (music == null) {
            if (target <= 0) { // don't start a song just to keep it silent
                return null;
            }
            music = new FadingMusic(sound, repeat);
            client.getSoundManager().play(music);
            LOGGER.debug("Copperca music started: {}", sound.id());
        }
        music.setTarget(target * MUSIC_VOLUME);
        return music;
    }

    private static void stopAll() {
        bossState = CoppercaMusicPayload.OFF;
        templeState = CoppercaMusicPayload.OFF;
        structureTrack = CoppercaMusicPayload.NONE;
        pigState = CoppercaMusicPayload.OFF;
        tearsState = CoppercaMusicPayload.OFF;
        StructureBossTunes.stop();
        MinecraftClient client = MinecraftClient.getInstance();
        if (pig != null) {
            client.getSoundManager().stop(pig);
            pig = null;
        }
        if (tears != null) {
            client.getSoundManager().stop(tears);
            tears = null;
        }
        if (temple != null) {
            client.getSoundManager().stop(temple);
            temple = null;
        }
        if (boss != null) {
            client.getSoundManager().stop(boss);
            boss = null;
        }
    }

    // Song (looping or not) with a volume that fades towards its target.
    private static class FadingMusic extends MovingSoundInstance {

        private static final float FADE_IN_STEP = 1.0F / (FADE_IN_SECONDS * 20.0F);
        private static final float FADE_OUT_STEP = 1.0F / (FADE_OUT_SECONDS * 20.0F);

        private float target = 1.0F;
        private boolean stopping = false;

        FadingMusic(SoundEvent sound, boolean repeat) {
            super(sound, SoundCategory.AMBIENT, SoundInstance.createRandom());
            this.repeat = repeat;
            this.repeatDelay = 0;
            this.volume = 0.0F;
            this.relative = true;
            this.attenuationType = SoundInstance.AttenuationType.NONE;
            this.x = 0.0;
            this.y = 0.0;
            this.z = 0.0;
        }

        void setTarget(float target) {
            this.target = target;
            this.stopping = false;
        }

        void fadeOutAndStop() {
            this.stopping = true;
        }

        @Override
        public boolean shouldAlwaysPlay() { // lets it start (and keep running) at volume 0
            return true;
        }

        @Override
        public void tick() {
            if (this.stopping) {
                this.volume = Math.max(0.0F, this.volume - FADE_OUT_STEP);
                if (this.volume <= 0.0F) {
                    this.setDone();
                }
            } else if (this.volume < this.target) {
                this.volume = Math.min(this.target, this.volume + FADE_IN_STEP);
            } else if (this.volume > this.target) {
                this.volume = Math.max(this.target, this.volume - FADE_OUT_STEP);
            }
        }
    }
}
