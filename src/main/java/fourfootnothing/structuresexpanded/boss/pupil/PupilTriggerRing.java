package fourfootnothing.structuresexpanded.boss.pupil;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BundleS2CPacket;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// While the Illusioner's Pupil waits: a wall of dust standing on the ground around the tower at its reach (arena.kind.reach();
// stepping inside lifts a player up into the fight), like Copperca's trial wall. Each player gets their own colour (darker
// blue the closer they are) and a warning chime from the wall's nearest point that speeds up and rises as they come closer.
public final class PupilTriggerRing {

    private static final double SHOW = 40;        // seen and heard by players up to this far outside the ring (also the colour fade)
    private static final double SPACING = 1.0;    // between columns
    private static final int ROWS = 6;
    private static final double ROW_HEIGHT = 0.6; // wall stands 3.6 blocks tall
    private static final int NEAR = 0x0B2A8F, FAR = 0xBFE6FF;
    private static final Map<UUID, List<Vec3d>> POINTS = new HashMap<>(); // per Pupil, on the ground

    // Every 5 ticks (PupilBoss.TRIGGER_INTERVAL).
    static void show(ServerWorld world, UUID pupil, PupilArena arena) {
        show(world, pupil, arena, player -> true);
    }

    // Only to the players 'shown' lets through (the Illusioner's: those not in its fight). Heard from the ground up to above the floor.
    public static void show(ServerWorld world, UUID pupil, PupilArena arena, java.util.function.Predicate<ServerPlayerEntity> shown) {
        List<ServerPlayerEntity> viewers = world.getPlayers(player -> !player.isSpectator() && shown.test(player)
                && arena.horizontalDistance(player.getPos()) <= arena.kind.reach() + SHOW
                && player.getY() >= arena.floorY - arena.kind.reachBelow() - SHOW && player.getY() <= arena.floorY + arena.kind.reach() + SHOW);
        if (viewers.isEmpty()) {
            return;
        }
        List<Vec3d> points = POINTS.get(pupil);
        if (points == null && (points = ground(world, arena)) != null) {
            POINTS.put(pupil, points);
        }
        if (points == null) {
            return;
        }
        long time = world.getTime();
        double drift = (time % 20) / 20.0 * ROW_HEIGHT; // rows drift up so the wall shimmers
        for (ServerPlayerEntity player : viewers) {
            double distance = Math.max(0, arena.horizontalDistance(player.getPos()) - arena.kind.reach());
            double t = Math.min(distance / SHOW, 1);
            DustParticleEffect dust = CoppercaDisplays.dust(CoppercaDisplays.lerpColor(NEAR, FAR, t), 1.4F);
            List<Packet<? super ClientPlayPacketListener>> packets = new ArrayList<>(points.size() * ROWS + 1);
            for (Vec3d point : points) {
                for (int r = 0; r < ROWS; r++) {
                    packets.add(new ParticleS2CPacket(dust, false, false, point.x, point.y + r * ROW_HEIGHT + drift, point.z, 0, 0, 0, 0, 1));
                }
            }
            int interval = 5 * (1 + (int) Math.round(t * 3)); // every 5 ticks at the wall .. every 20 far away
            if (time % interval == 0) {
                packets.add(chime(world, player, arena, distance, t));
            }
            player.networkHandler.sendPacket(new BundleS2CPacket(packets));
        }
    }

    // Only this player hears it, from the wall's nearest point; the range is stretched so it always reaches them and fades with distance.
    private static PlaySoundS2CPacket chime(ServerWorld world, ServerPlayerEntity player, PupilArena arena, double distance, double t) {
        double dx = player.getX() - arena.centre.x, dz = player.getZ() - arena.centre.z, length = Math.max(Math.hypot(dx, dz), 1e-6);
        double x = arena.centre.x + dx / length * arena.kind.reach(), z = arena.centre.z + dz / length * arena.kind.reach();
        float volume = (float) Math.max(1, (distance + 8) / 16); // above 1 only adds range (16 per 1)
        return new PlaySoundS2CPacket(SoundEvents.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.HOSTILE, x, player.getY(), z, volume, (float) (1.6 - t), world.getRandom().nextLong());
    }

    // The ring's points on top of the ground; null while part of it isn't loaded (never loads chunks).
    @Nullable
    private static List<Vec3d> ground(ServerWorld world, PupilArena arena) {
        int count = (int) Math.ceil(2 * Math.PI * arena.kind.reach() / SPACING);
        List<Vec3d> points = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double angle = i * 2 * Math.PI / count;
            double x = arena.centre.x + Math.cos(angle) * arena.kind.reach(), z = arena.centre.z + Math.sin(angle) * arena.kind.reach();
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            if (!world.isChunkLoaded(bx >> 4, bz >> 4)) {
                return null;
            }
            points.add(new Vec3d(x, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, bx, bz) + 0.15, z));
        }
        return points;
    }

    static void clearAll() {
        POINTS.clear();
    }
}
