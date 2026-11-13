package fourfootnothing.structuresexpanded.boss.nethercage;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Porky's giant sweep (every 6s): half a second after his grunt his axe sweeps the half circle in front of him, hurting and
// throwing back everyone in it.
public class PorkySweep {

    private static final int WINDUP = 10;
    private static final double REACH = 4.5;
    private static final float DAMAGE = 8; // 4 hearts
    private static final double PUSH = 1.1, LIFT = 0.4;

    private static final Map<UUID, Integer> WINDUPS = new HashMap<>(); // ticks until the sweep lands

    static void clear() {
        WINDUPS.clear();
    }

    static void stop(UUID id) {
        WINDUPS.remove(id);
    }

    static void start(MobEntity porky, ServerWorld world) {
        WINDUPS.put(porky.getUuid(), WINDUP);
        CoppercaDisplays.playSound(world, porky.getPos(), "minecraft:entity.piglin_brute.angry", 1.5F, 0.5F);
    }

    // Every tick while Porky fights.
    static void tick(MobEntity porky, ServerWorld world) {
        Integer left = WINDUPS.get(porky.getUuid());
        if (left == null) {
            return;
        }
        if (left > 1) {
            WINDUPS.put(porky.getUuid(), left - 1);
            return;
        }
        WINDUPS.remove(porky.getUuid());
        porky.swingHand(Hand.MAIN_HAND);
        Vec3d at = porky.getPos();
        Vec3d facing = Vec3d.fromPolar(0, porky.getBodyYaw());
        CoppercaDisplays.playSound(world, at, "minecraft:entity.player.attack.sweep", 2F, 0.5F);
        for (int degrees = -90; degrees <= 90; degrees += 15) { // the arc his axe goes through
            Vec3d out = facing.rotateY((float) Math.toRadians(degrees));
            for (double reach = 1.5; reach <= REACH; reach += 1.5) {
                CoppercaDisplays.particle(world, ParticleTypes.SWEEP_ATTACK, at.x + out.x * reach, at.y + 1, at.z + out.z * reach, 1, 0, 0, 0, 0);
            }
        }
        for (ServerPlayerEntity player : StructureBosses.fighters(world, at, REACH)) {
            Vec3d toward = player.getPos().subtract(at).multiply(1, 0, 1);
            Vec3d direction = toward.lengthSquared() < 1.0E-4 ? facing : toward.normalize();
            if (direction.dotProduct(facing) < 0 || Math.abs(player.getY() - at.y) > 2.5) {
                continue; // behind him
            }
            player.damage(world, world.getDamageSources().mobAttack(porky), DAMAGE);
            player.setVelocity(direction.x * PUSH, LIFT, direction.z * PUSH);
            player.velocityModified = true;
        }
    }
}
