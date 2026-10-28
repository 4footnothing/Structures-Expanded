package fourfootnothing.structuresexpanded.boss.nethercage;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Pigspeare's dash (every 5s): charges straight at a player for up to 12 ticks; reaching them = a hit that throws them back.
public class PigspeareDash {

    private static final double RANGE = 20;
    private static final double SPEED = 1.2;  // blocks per tick
    private static final int DURATION = 12;
    private static final double PUSH = 1.4;
    private static final double LIFT = 0.5;

    private static final class Dash {
        final UUID target;
        int ticks = DURATION;

        Dash(UUID target) {
            this.target = target;
        }
    }

    private static final Map<UUID, Dash> DASHES = new HashMap<>();

    static void clear() {
        DASHES.clear();
    }

    static void stop(UUID id) {
        DASHES.remove(id);
    }

    static void start(MobEntity pigspeare, ServerWorld world) {
        ServerPlayerEntity target = pigspeare.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player) && player.squaredDistanceTo(pigspeare) <= RANGE * RANGE
                ? player : StructureBosses.nearestFighter(world, pigspeare.getPos(), RANGE);
        if (target == null) {
            return;
        }
        DASHES.put(pigspeare.getUuid(), new Dash(target.getUuid()));
        CoppercaDisplays.playSound(world, pigspeare.getPos(), "minecraft:entity.piglin_brute.angry", 1.5F, 1.3F);
        CoppercaDisplays.playSound(world, pigspeare.getPos(), "minecraft:entity.player.attack.sweep", 1.0F, 0.6F);
    }

    // Every tick while Pigspeare fights.
    static void tick(MobEntity pigspeare, ServerWorld world) {
        Dash dash = DASHES.get(pigspeare.getUuid());
        if (dash == null) {
            return;
        }
        if (!(world.getPlayerByUuid(dash.target) instanceof ServerPlayerEntity target) || !CoppercaDisplays.isFighter(target) || --dash.ticks < 0) {
            DASHES.remove(pigspeare.getUuid());
            return;
        }
        Vec3d toward = target.getPos().subtract(pigspeare.getPos()).multiply(1, 0, 1);
        Vec3d direction = toward.lengthSquared() < 1.0E-4 ? new Vec3d(1, 0, 0) : toward.normalize();
        if (pigspeare.getBoundingBox().expand(0.6).intersects(target.getBoundingBox())) {
            pigspeare.tryAttack(world, target);
            target.setVelocity(direction.x * PUSH, LIFT, direction.z * PUSH);
            target.velocityModified = true;
            CoppercaDisplays.playSound(world, target.getPos(), "minecraft:entity.player.attack.knockback", 1.5F, 0.7F);
            DASHES.remove(pigspeare.getUuid());
            return;
        }
        pigspeare.setVelocity(direction.x * SPEED, pigspeare.getVelocity().y, direction.z * SPEED);
        pigspeare.velocityModified = true;
        float yaw = (float) (MathHelper.atan2(direction.z, direction.x) * MathHelper.DEGREES_PER_RADIAN) - 90;
        pigspeare.setYaw(yaw);
        pigspeare.setBodyYaw(yaw);
        pigspeare.setHeadYaw(yaw);
        CoppercaDisplays.particle(world, ParticleTypes.CLOUD, pigspeare.getX(), pigspeare.getY() + 0.2, pigspeare.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
        CoppercaDisplays.particle(world, ParticleTypes.FLAME, pigspeare.getX(), pigspeare.getY() + 0.5, pigspeare.getZ(), 2, 0.2, 0.3, 0.2, 0.01);
    }
}
