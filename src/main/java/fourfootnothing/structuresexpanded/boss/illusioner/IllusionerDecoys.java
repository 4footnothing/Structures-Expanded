package fourfootnothing.structuresexpanded.boss.illusioner;

import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Phase 3, every 15s: six copies of the Illusioner (IllusionerClones: harmless, a hit makes one vanish) appear round a player and
// spin round them for 8s, always facing them, to distract them from the real one.
final class IllusionerDecoys {

    private static final int COUNT = 6, LIFE = 160;
    private static final double RADIUS = 4, SPIN = 0.07;

    private static final class Ring {
        final ServerWorld world;
        final UUID owner, player;
        final List<UUID> copies = new ArrayList<>();
        int age;

        Ring(ServerWorld world, UUID owner, UUID player) {
            this.world = world;
            this.owner = owner;
            this.player = player;
        }
    }

    private static final List<Ring> RINGS = new ArrayList<>();

    static void start(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        List<ServerPlayerEntity> players = IllusionerBoss.fighters(world, fight);
        if (players.isEmpty()) {
            return;
        }
        ServerPlayerEntity player = players.get(world.getRandom().nextInt(players.size()));
        Ring ring = new Ring(world, fight.id, player.getUuid());
        for (int i = 0; i < COUNT; i++) {
            Vec3d at = spot(player, ring, i);
            Entity copy = IllusionerClones.copy(world, boss, at, yawTo(at, player.getPos()));
            if (copy != null) {
                ring.copies.add(copy.getUuid());
            }
        }
        RINGS.add(ring);
    }

    private static Vec3d spot(ServerPlayerEntity player, Ring ring, int i) {
        double angle = ring.age * SPIN + i * 2 * Math.PI / COUNT;
        return player.getPos().add(Math.cos(angle) * RADIUS, 0, Math.sin(angle) * RADIUS);
    }

    private static float yawTo(Vec3d from, Vec3d to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    static void tick(ServerWorld world) {
        RINGS.removeIf(ring -> {
            if (ring.world != world) {
                return false;
            }
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(ring.player);
            if (++ring.age > LIFE || player == null || !player.isAlive() || player.getWorld() != world) {
                clear(world, ring);
                return true;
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
        RINGS.removeIf(ring -> {
            if (ring.owner.equals(owner)) {
                clear(world, ring);
                return true;
            }
            return false;
        });
    }

    static void clearAll() {
        RINGS.clear(); // copies left over are removed when they load (IllusionerClones)
    }
}
