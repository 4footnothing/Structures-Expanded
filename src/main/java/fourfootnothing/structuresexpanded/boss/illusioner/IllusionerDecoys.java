package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Phase 3, every 15s: six copies of the Illusioner (IllusionerClones: harmless, a hit makes one vanish) appear round a player and
// spin round them for 8s, always facing them, to distract them from the real one (also round every player in its last stand,
// IllusionerLastStand). Saved with the world (the copies aren't: made again).
final class IllusionerDecoys {

    private static final int COUNT = 6, LIFE = 160;
    private static final double RADIUS = 4, SPIN = 0.07;

    private static final class Ring {
        static final Codec<Ring> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("owner").forGetter(r -> r.owner),
                Uuids.INT_STREAM_CODEC.fieldOf("player").forGetter(r -> r.player),
                Codec.INT.fieldOf("age").forGetter(r -> r.age)
        ).apply(instance, (owner, player, age) -> {
            Ring ring = new Ring(owner, player);
            ring.age = age;
            ring.loaded = true;
            return ring;
        }));

        final UUID owner, player;
        final List<UUID> copies = new ArrayList<>();
        int age;
        boolean loaded; // read from a save: its copies are made again

        Ring(UUID owner, UUID player) {
            this.owner = owner;
            this.player = player;
        }
    }

    private static final SavedList<Ring> RINGS = new SavedList<>("illusioner_decoys", Ring.CODEC);

    static void register() { // loads the saved list's type at startup
    }

    static void start(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        List<ServerPlayerEntity> players = IllusionerBoss.fighters(world, fight);
        if (players.isEmpty()) {
            return;
        }
        ring(world, boss, fight, players.get(world.getRandom().nextInt(players.size())));
    }

    static void ring(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, ServerPlayerEntity player) {
        Ring ring = new Ring(fight.id, player.getUuid());
        spawn(world, boss, ring, player);
        RINGS.of(world).add(ring);
    }

    private static void spawn(ServerWorld world, MobEntity boss, Ring ring, ServerPlayerEntity player) {
        for (int i = 0; i < COUNT; i++) {
            Vec3d at = spot(player, ring, i);
            Entity copy = IllusionerClones.copy(world, boss, at, yawTo(at, player.getPos()));
            if (copy != null) {
                ring.copies.add(copy.getUuid());
            }
        }
    }

    private static Vec3d spot(ServerPlayerEntity player, Ring ring, int i) {
        double angle = ring.age * SPIN + i * 2 * Math.PI / COUNT;
        return player.getPos().add(Math.cos(angle) * RADIUS, 0, Math.sin(angle) * RADIUS);
    }

    private static float yawTo(Vec3d from, Vec3d to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    static void tick(ServerWorld world) {
        RINGS.of(world).removeIf(ring -> {
            if (SavedList.waits(world, ring.owner)) {
                return false;
            }
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(ring.player);
            if (++ring.age > LIFE || player == null || !player.isAlive() || player.getWorld() != world) {
                clear(world, ring);
                return true;
            }
            if (ring.loaded && world.getEntity(ring.owner) instanceof MobEntity boss) {
                ring.loaded = false;
                spawn(world, boss, ring, player);
            }
            for (int i = 0; i < ring.copies.size(); i++) {
                if (world.getEntity(ring.copies.get(i)) instanceof MobEntity copy) {
                    Vec3d at = spot(player, ring, i);
                    float yaw = yawTo(at, player.getPos());
                    copy.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0);
                    copy.setHeadYaw(yaw);
                    copy.setBodyYaw(yaw);
                }
            }
            return false;
        });
    }

    private static void clear(ServerWorld world, Ring ring) {
        ring.copies.forEach(id -> {
            Entity copy = world.getEntity(id);
            if (copy != null) {
                IllusionerClones.poof(world, copy.getPos());
                copy.discard();
            }
        });
    }

    static void clear(ServerWorld world, UUID owner) {
        RINGS.of(world).removeIf(ring -> {
            if (ring.owner.equals(owner)) {
                clear(world, ring);
                return true;
            }
            return false;
        });
    }
}
