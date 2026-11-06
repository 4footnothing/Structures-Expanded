package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Heated Up (HeatedUp.tick, walking on the ground): burnt footprints behind them, a flat charred print a step, left and right, that
// smoke and are gone after 1.5s (few at once: a sprinting player leaves about 7).
public final class HeatedFootprints {

    private static final String TAG = "heated_footprint";
    private static final double STRIDE = 0.8, SIDE = 0.13;
    private static final float WIDTH = 0.2F, LENGTH = 0.36F, THICK = 0.01F;
    private static final int LIFE = 30;
    private static final BlockState CHAR = Blocks.COAL_BLOCK.getDefaultState();

    private record Step(Vec3d pos, boolean left) {
    }

    private record Print(ServerWorld world, UUID display, long until) {
    }

    private static final Map<UUID, Step> STEPS = new HashMap<>();
    private static final List<Print> PRINTS = new ArrayList<>();

    public static void register() {
        CoppercaDisplays.registerTag(TAG); // left after a restart: swept
        ServerTickEvents.END_WORLD_TICK.register(world -> PRINTS.removeIf(print -> {
            if (print.world == world && world.getTime() >= print.until) {
                CoppercaDisplays.discard(world, print.display);
                return true;
            }
            return false;
        }));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            PRINTS.clear();
            STEPS.clear();
        });
    }

    // Every tick for a Heated Up player who isn't gliding.
    static void step(ServerWorld world, ServerPlayerEntity player) {
        if (!player.isOnGround() || player.isTouchingWater() || player.isInLava()) {
            return;
        }
        Vec3d feet = player.getPos();
        Step last = STEPS.get(player.getUuid());
        if (last != null && last.pos.squaredDistanceTo(feet.x, last.pos.y, feet.z) < STRIDE * STRIDE && Math.abs(last.pos.y - feet.y) < 1) {
            return;
        }
        boolean left = last == null || !last.left;
        STEPS.put(player.getUuid(), new Step(feet, left));
        double yaw = Math.toRadians(player.getYaw());
        Vec3d side = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw)).multiply(left ? SIDE : -SIDE); // facing is (-sin, 0, cos)
        Vec3d at = feet.add(side).add(0, 0.005, 0);
        UUID display = CoppercaDisplays.summonBlock(world, at, CHAR, TAG, print(-yaw), 0);
        PRINTS.add(new Print(world, display, world.getTime() + LIFE));
        CoppercaDisplays.particle(world, ParticleTypes.SMOKE, at.x, at.y + 0.05, at.z, 1, 0.05, 0.01, 0.05, 0.005);
    }

    // A flat print centred on the display, its length along the way they walk.
    private static AffineTransformation print(double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle), cx = WIDTH / 2, cz = LENGTH / 2;
        Vector3f shift = new Vector3f((float) -(cx * cos + cz * sin), 0, (float) -(-cx * sin + cz * cos));
        return new AffineTransformation(shift, new Quaternionf().rotationY((float) angle), new Vector3f(WIDTH, THICK, LENGTH), new Quaternionf());
    }

    static void forget(UUID player) {
        STEPS.remove(player);
    }
}
