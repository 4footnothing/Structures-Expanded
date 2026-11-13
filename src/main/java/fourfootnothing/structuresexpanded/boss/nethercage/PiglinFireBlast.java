package fourfootnothing.structuresexpanded.boss.nethercage;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.golem.GolemBlast;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;

// Nether cage fire blasts: a piglin landing after its drop, Porky's flame blast (5s) and Pigticus's flame explosion (10s, a ring of fire closing round him first).
public class PiglinFireBlast {

    private static final int RING_PARTICLES = 32;
    private static final float SLAM_DAMAGE = 8;     // 4 hearts
    private static final int SLAM_FIRE_TICKS = 80;
    private static final double SLAM_RADIUS = 6;
    private static final int BURST_PARTICLES = 160;
    private static final double BURST_SPEED = 0.45;
    private static final int WARNING_PARTICLES = 48;
    private static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

    // Lands from its perch: players nearby are thrown back.
    static void landing(MobEntity piglin, ServerWorld world) {
        world.syncWorldEvent(WorldEvents.SMASH_ATTACK, piglin.getSteppingPos(), 750);
        blast(world, piglin.getPos(), 7, 1.3, 0.5);
    }

    // Porky: a burst of flame that pushes players partway back.
    static void flameBlast(MobEntity porky, ServerWorld world) {
        porky.swingHand(Hand.MAIN_HAND);
        CoppercaDisplays.playSound(world, porky.getPos(), "minecraft:entity.blaze.shoot", 1.5F, 0.8F);
        blast(world, porky.getPos(), 6, 0.9, 0.35);
    }

    // Pigticus, before his flame explosion: a ring of fire at its reach closes round him (progress 0 to 1).
    static void warning(MobEntity pigticus, ServerWorld world, double progress) {
        if (world.getTime() % 2 != 0) {
            return;
        }
        Vec3d at = pigticus.getPos();
        for (int i = 0, lit = (int) Math.ceil(WARNING_PARTICLES * progress); i < lit; i++) {
            double angle = i * 2 * Math.PI / WARNING_PARTICLES;
            CoppercaDisplays.particle(world, ParticleTypes.FLAME, at.x + Math.cos(angle) * SLAM_RADIUS, at.y + 0.2, at.z + Math.sin(angle) * SLAM_RADIUS, 1, 0.05, 0.05, 0.05, 0);
        }
    }

    // Pigticus: slams the ground and flames shoot out all around him like an explosion (damage, burning, knockback).
    static void flameExplosion(MobEntity pigticus, ServerWorld world) {
        pigticus.swingHand(Hand.MAIN_HAND);
        Vec3d at = pigticus.getPos();
        world.syncWorldEvent(WorldEvents.SMASH_ATTACK, pigticus.getSteppingPos(), 750);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.blaze.shoot", 1.5F, 0.6F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.piglin_brute.angry", 1.5F, 0.7F);
        Vec3d centre = at.add(0, pigticus.getHeight() * 0.5, 0);
        for (int i = 0; i < BURST_PARTICLES; i++) { // evenly spread directions on a sphere (golden angle), count 0 = velocity mode
            double y = 1 - 2.0 * (i + 0.5) / BURST_PARTICLES, ring = Math.sqrt(1 - y * y), angle = i * GOLDEN_ANGLE;
            double x = Math.cos(angle) * ring, z = Math.sin(angle) * ring;
            CoppercaDisplays.particle(world, ParticleTypes.FLAME, centre.x + x * 0.4, centre.y + y * 0.4, centre.z + z * 0.4, 0, x, y, z, BURST_SPEED);
        }
        for (ServerPlayerEntity player : StructureBosses.fighters(world, at, SLAM_RADIUS)) {
            player.damage(world, world.getDamageSources().mobAttack(pigticus), SLAM_DAMAGE);
            player.setOnFireForTicks(SLAM_FIRE_TICKS);
        }
        blast(world, at, SLAM_RADIUS, 1.2, 0.55);
    }

    private static void blast(ServerWorld world, Vec3d centre, double radius, double push, double lift) {
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.generic.explode", 1.5F, 0.8F);
        CoppercaDisplays.playSound(world, centre, "minecraft:item.firecharge.use", 1.5F, 0.7F);
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION, centre.x, centre.y + 0.5, centre.z, 2, 0.4, 0.2, 0.4, 0);
        CoppercaDisplays.particle(world, ParticleTypes.LAVA, centre.x, centre.y + 0.3, centre.z, 12, 1, 0.2, 1, 0);
        for (int i = 0; i < RING_PARTICLES; i++) { // flame ring flying outwards (count 0 = velocity mode)
            double angle = i * 2 * Math.PI / RING_PARTICLES, cos = Math.cos(angle), sin = Math.sin(angle);
            CoppercaDisplays.particle(world, ParticleTypes.FLAME, centre.x + cos * 0.5, centre.y + 0.3, centre.z + sin * 0.5, 0, cos, 0.02, sin, radius * 0.06);
        }
        GolemBlast.push(world, centre, radius, push, lift);
    }
}
