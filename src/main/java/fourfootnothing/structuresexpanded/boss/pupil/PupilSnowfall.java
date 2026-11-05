package fourfootnothing.structuresexpanded.boss.pupil;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.random.Random;

// Phase 3 of the Illusioner's Pupil: snow falls on the ice circle.
public final class PupilSnowfall {

    private static final int PER_TICK = 14;
    private static final double HEIGHT = 14, FALL = 0.12, DRIFT = 0.03;

    public static void tick(ServerWorld world, PupilArena arena) {
        Random random = world.getRandom();
        for (int i = 0; i < PER_TICK; i++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = arena.radius * Math.sqrt(random.nextDouble()); // even spread
            double x = arena.centre.x + Math.cos(angle) * distance, z = arena.centre.z + Math.sin(angle) * distance;
            double y = arena.floorY + 2 + random.nextDouble() * HEIGHT;
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, x, y, z, 0,
                    (random.nextDouble() - 0.5) * DRIFT, -FALL, (random.nextDouble() - 0.5) * DRIFT, 1); // count 0: a velocity
        }
    }
}
