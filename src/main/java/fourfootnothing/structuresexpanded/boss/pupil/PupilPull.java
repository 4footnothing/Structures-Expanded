package fourfootnothing.structuresexpanded.boss.pupil;

import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Moves a player along a path for the Illusioner's Pupil (blasted to the circle's edge, pulled in when it dies).
// Moved server-side and teleported each tick, so nothing can hold them; no fall damage after.
public final class PupilPull {

    private record Pull(ServerWorld world, List<Vec3d> path, double speed) {
    }

    private static final Map<UUID, Pull> PULLS = new HashMap<>();

    public static void start(ServerPlayerEntity player, double speed, Vec3d... path) {
        PULLS.put(player.getUuid(), new Pull((ServerWorld) player.getWorld(), new ArrayList<>(List.of(path)), speed));
    }

    // Also while the ice hand has them (PupilIceHand).
    public static boolean isPulled(ServerPlayerEntity player) {
        return PULLS.containsKey(player.getUuid()) || PupilIceHand.isHeld(player);
    }

    static void clear() {
        PULLS.clear();
    }

    static void tick(ServerWorld world) {
        Iterator<Map.Entry<UUID, Pull>> it = PULLS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Pull> entry = it.next();
            Pull pull = entry.getValue();
            if (pull.world != world) {
                continue;
            }
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(entry.getKey());
            if (player == null || !player.isAlive() || player.getWorld() != world || pull.path.isEmpty()) {
                it.remove();
                continue;
            }
            Vec3d pos = player.getPos();
            double left = pull.speed;
            while (left > 0 && !pull.path.isEmpty()) { // several waypoints can pass in one tick
                Vec3d to = pull.path.getFirst();
                double distance = pos.distanceTo(to);
                if (distance <= left) {
                    pos = to;
                    left -= distance;
                    pull.path.removeFirst();
                } else {
                    pos = pos.add(to.subtract(pos).multiply(left / distance));
                    left = 0;
                }
            }
            player.networkHandler.requestTeleport(new PlayerPosition(pos, Vec3d.ZERO, 0, 0), PositionFlag.ROT); // keeps their view
            player.onLanding(); // no fall damage
        }
    }
}
