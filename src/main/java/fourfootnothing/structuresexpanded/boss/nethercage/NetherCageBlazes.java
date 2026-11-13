package fourfootnothing.structuresexpanded.boss.nethercage;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.BlazeEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;

// The cage's blazes during a fight: silent and without a target while a piglin is out; from a piglin's death until the next
// one drops each shoots a fireball at the nearest player every 12 ticks.
public class NetherCageBlazes {

    private static final int SHOT_INTERVAL = 12;
    private static final double RANGE = 32;

    static void tick(ServerWorld world, Box inside, boolean shooting) {
        for (BlazeEntity blaze : world.getEntitiesByClass(BlazeEntity.class, inside, LivingEntity::isAlive)) {
            blaze.setSilent(true);
            if (!shooting) {
                blaze.setTarget(null);
            } else if ((world.getTime() + blaze.getId()) % SHOT_INTERVAL == 0) {
                shoot(world, blaze);
            }
        }
    }

    // The fight is off: they sound like blazes again.
    static void wake(ServerWorld world, Box inside) {
        world.getEntitiesByClass(BlazeEntity.class, inside, BlazeEntity::isSilent).forEach(blaze -> blaze.setSilent(false));
    }

    private static void shoot(ServerWorld world, BlazeEntity blaze) {
        Vec3d from = blaze.getPos().add(0, blaze.getHeight() * 0.5, 0);
        ServerPlayerEntity target = StructureBosses.nearestFighter(world, from, RANGE);
        if (target == null) {
            return;
        }
        SmallFireballEntity fireball = new SmallFireballEntity(world, blaze, target.getBoundingBox().getCenter().subtract(from).normalize());
        fireball.setPosition(from);
        world.spawnEntity(fireball);
        world.syncWorldEvent(null, WorldEvents.BLAZE_SHOOTS, blaze.getBlockPos(), 0);
    }
}
