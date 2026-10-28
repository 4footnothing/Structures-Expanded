package fourfootnothing.structuresexpanded.boss.golem;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;

// Golem's blast (every 10s): a shockwave that throws every nearby player back. No damage.
public class GolemBlast {

    private static final double RADIUS = 12;
    private static final double PUSH = 1.6;  // horizontal launch speed right next to him (less further away)
    private static final double LIFT = 0.6;
    private static final int RING_PARTICLES = 40;

    static void blast(IronGolemEntity golem, ServerWorld world) {
        Vec3d centre = golem.getPos();
        world.sendEntityStatus(golem, EntityStatuses.PLAY_ATTACK_SOUND); // arm swing
        world.syncWorldEvent(WorldEvents.SMASH_ATTACK, golem.getSteppingPos(), 750);
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.generic.explode", 1.5F, 0.6F);
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.iron_golem.damage", 1.0F, 0.5F);
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION, centre.x, centre.y + 1, centre.z, 3, 0.5, 0.5, 0.5, 0);
        for (int i = 0; i < RING_PARTICLES; i++) { // ring flying outwards (count 0 = velocity mode)
            double angle = i * 2 * Math.PI / RING_PARTICLES, cos = Math.cos(angle), sin = Math.sin(angle);
            CoppercaDisplays.particle(world, ParticleTypes.CLOUD, centre.x + cos, centre.y + 0.4, centre.z + sin, 0, cos, 0.02, sin, 0.9);
        }
        push(golem, world, RADIUS, PUSH, LIFT);
    }

    // Throws every survival player within radius away from the mob (shared with Raverphalas's roar).
    public static void push(MobEntity mob, ServerWorld world, double radius, double push, double lift) {
        push(world, mob.getPos(), radius, push, lift);
    }

    // Same from any point (the nether cage's fire blasts).
    public static void push(ServerWorld world, Vec3d centre, double radius, double push, double lift) {
        for (ServerPlayerEntity player : StructureBosses.fighters(world, centre, radius)) {
            Vec3d away = player.getPos().subtract(centre).multiply(1, 0, 1);
            double distance = away.length();
            Vec3d direction = distance < 0.01 ? new Vec3d(1, 0, 0) : away.multiply(1 / distance);
            double strength = push * (1 - distance / (radius * 1.5));
            player.setVelocity(direction.x * strength, lift, direction.z * strength);
            player.velocityModified = true;
        }
    }
}
