package fourfootnothing.structuresexpanded.boss.pupil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// Moves a player along a path for the Illusioner's Pupil (blasted to the circle's edge, pulled in when it dies).
// Moved server-side and teleported each tick, so nothing can hold them; no fall damage after. Saved with the world (a player who left
// the game goes on along it when back, unless the circle it ends on is gone by then).
public final class PupilPull {

    private record Pull(UUID player, List<Vec3d> path, double speed) {
        static final Codec<Pull> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("player").forGetter(Pull::player),
                Vec3d.CODEC.listOf().xmap(list -> (List<Vec3d>) new ArrayList<>(list), List::copyOf).fieldOf("path").forGetter(Pull::path),
                Codec.DOUBLE.fieldOf("speed").forGetter(Pull::speed)
        ).apply(instance, Pull::new));
    }

    private static final SavedList<Pull> PULLS = new SavedList<>("pupil_pulls", Pull.CODEC);
    private static final Set<UUID> AWAY = new HashSet<>(); // pulled players seen out of the game (after a restart: everyone at first)

    static void register() { // loads the saved list's type at startup
    }

    public static void start(ServerPlayerEntity player, double speed, Vec3d... path) {
        List<Pull> pulls = PULLS.of(player.getWorld());
        pulls.removeIf(pull -> pull.player().equals(player.getUuid()));
        pulls.add(new Pull(player.getUuid(), new ArrayList<>(List.of(path)), speed));
    }

    // Also while the ice hand has them (PupilIceHand).
    public static boolean isPulled(ServerPlayerEntity player) {
        return PULLS.of(player.getWorld()).stream().anyMatch(pull -> pull.player().equals(player.getUuid())) || PupilIceHand.isHeld(player);
    }

    static void tick(ServerWorld world) {
        Iterator<Pull> it = PULLS.of(world).iterator();
        while (it.hasNext()) {
            Pull pull = it.next();
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(pull.player());
            if (player == null) {
                AWAY.add(pull.player());
                continue; // left the game: goes on when back
            }
            if (!player.isAlive() || player.getWorld() != world || pull.path.isEmpty()
                    || AWAY.remove(pull.player()) && world.getBlockState(BlockPos.ofFloored(pull.path.getLast()).down()).isAir()) { // back, its circle gone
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
