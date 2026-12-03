package fourfootnothing.structuresexpanded.advancement;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.block.jukebox.JukeboxManager;
import net.minecraft.block.jukebox.JukeboxSong;
import net.minecraft.block.jukebox.JukeboxSongs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.ChickenEntity;
import net.minecraft.entity.passive.ParrotEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.gen.structure.StructureKeys;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

// The To The Tune Of Music branch. Each playing jukebox (JukeboxManagerMixin) keeps the player who put its disc in
// (JukeboxPlayableComponentMixin) and the players who heard it from the start (within 64 blocks, a record's range). Every second
// the mobs round it count for that player; a song that ends counts for Musicophile for everyone still in range. Note blocks: NoteBlockMixin.
public final class MusicAdvancements {

    private static final double RANGE = 64, NEAR = 10, DANCE = 3; // parrots dance within 3 blocks (vanilla, client side)
    private static final Map<JukeboxManager, Session> SESSIONS = new WeakHashMap<>(); // managers live as long as their jukebox

    private static final class Session {
        final ServerWorld world;
        final BlockPos pos;
        final RegistryEntry<JukeboxSong> song;
        final Set<UUID> listeners;
        @Nullable UUID player;

        Session(ServerWorld world, BlockPos pos, RegistryEntry<JukeboxSong> song) {
            this.world = world;
            this.pos = pos.toImmutable();
            this.song = song;
            this.listeners = world.getPlayers(this::hears).stream().map(Entity::getUuid).collect(Collectors.toSet());
        }

        boolean hears(ServerPlayerEntity player) {
            return player.getPos().isInRange(Vec3d.ofCenter(pos), RANGE);
        }
    }

    private MusicAdvancements() {
    }

    public static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ChickenEntity && source.isOf(DamageTypes.LAVA)) {
                SESSIONS.values().stream().filter(session -> session.world == entity.getWorld() && session.song.matchesKey(JukeboxSongs.LAVA_CHICKEN)
                        && entity.getPos().isInRange(Vec3d.ofCenter(session.pos), NEAR)).forEach(session -> grant(session, "not_the_right_time_for_music"));
            }
            return true;
        });
    }

    public static void started(JukeboxManager jukebox, ServerWorld world, BlockPos pos, RegistryEntry<JukeboxSong> song) {
        SESSIONS.put(jukebox, new Session(world, pos, song));
    }

    public static void playedBy(JukeboxManager jukebox, ServerPlayerEntity player) {
        Session session = SESSIONS.get(jukebox);
        if (session != null) {
            session.player = player.getUuid();
            mobs(session);
        }
    }

    public static void second(JukeboxManager jukebox) {
        Session session = SESSIONS.get(jukebox);
        if (session != null) {
            session.listeners.removeIf(id -> !(session.world.getPlayerByUuid(id) instanceof ServerPlayerEntity player) || !session.hears(player));
            mobs(session);
        }
    }

    public static void finished(JukeboxManager jukebox) {
        second(jukebox);
        Session session = SESSIONS.remove(jukebox);
        if (session != null && session.song.getKey().isPresent() && session.song.getKey().get().getValue().getNamespace().equals("minecraft")) {
            String song = session.song.getKey().get().getValue().getPath();
            session.listeners.forEach(id -> {
                if (session.world.getPlayerByUuid(id) instanceof ServerPlayerEntity player) {
                    ProgressAdvancements.grant(player, "music/musicophile", song);
                }
            });
        }
    }

    public static void stopped(JukeboxManager jukebox) {
        SESSIONS.remove(jukebox);
    }

    // NoteBlockMixin: a player played a note (every instrument but a custom player head's counts for Sampling All Beats).
    public static void notePlayed(@Nullable Entity entity, NoteBlockInstrument instrument) {
        if (entity instanceof ServerPlayerEntity player) {
            ProgressAdvancements.grant(player, "music/making_a_beat", "played");
            if (instrument != NoteBlockInstrument.CUSTOM_HEAD) {
                ProgressAdvancements.grant(player, "music/sampling_all_beats", instrument.asString());
            }
        }
    }

    private static void mobs(Session session) {
        if (session.player == null) {
            return;
        }
        List<MobEntity> mobs = session.world.getEntitiesByClass(MobEntity.class, new Box(session.pos).expand(NEAR), Entity::isAlive);
        if (!mobs.isEmpty()) {
            grant(session, "spread_the_music");
        }
        if (session.song.matchesKey(JukeboxSongs.CHIRP) && !session.world.getEntitiesByClass(ParrotEntity.class, new Box(session.pos).expand(DANCE), Entity::isAlive).isEmpty()) {
            grant(session, "parrot_party");
        }
        if (session.song.matchesKey(JukeboxSongs.PIGSTEP)
                && session.world.getStructureAccessor().getStructureContaining(session.pos, entry -> entry.matchesKey(StructureKeys.BASTION_REMNANT)).hasChildren()) {
            grant(session, "piglin_performance");
        }
        if (session.song.matchesKey(JukeboxSongs.WARD) && mobs.stream().anyMatch(mob -> mob instanceof WardenEntity)) {
            grant(session, "weary_of_the_warden");
        }
        if (session.song.matchesKey(JukeboxSongs.CAT) && mobs.stream().anyMatch(mob -> mob instanceof CatEntity)) {
            grant(session, "cat_craving");
        }
    }

    private static void grant(Session session, String name) {
        if (session.player != null && session.world.getPlayerByUuid(session.player) instanceof ServerPlayerEntity player) {
            ProgressAdvancements.grant(player, "music/" + name, "done");
        }
    }
}
