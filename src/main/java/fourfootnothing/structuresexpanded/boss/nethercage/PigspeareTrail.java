package fourfootnothing.structuresexpanded.boss.nethercage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;

// Pigspeare's fire trail: flames come off his feet and stay where he ran for 2s; touching them hurts (no burning).
public class PigspeareTrail {

    private static final int LIFE = 40;
    private static final double SPACING = 0.6; // a new ember once he has moved this far
    private static final double REACH = 0.8;   // sideways from an ember
    private static final float DAMAGE = 3;     // 1.5 hearts a touch (hurt cooldown as usual)
    private static final int HOT_AFTER = 5;    // the flames right at his feet don't hurt yet

    record Ember(Vec3d pos, long until) { // until: world time; kept in its saved fight
        static final Codec<Ember> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("pos").forGetter(Ember::pos),
                Codec.LONG.fieldOf("until").forGetter(Ember::until)
        ).apply(instance, Ember::new));
    }

    // Every tick while Pigspeare fights.
    static void tick(MobEntity pigspeare, ServerWorld world, NetherCageBosses.Fight fight) {
        ArrayDeque<Ember> trail = fight.embers;
        long time = world.getTime();
        while (!trail.isEmpty() && trail.peekFirst().until() <= time) {
            trail.pollFirst();
        }
        Vec3d feet = pigspeare.getPos();
        if (trail.isEmpty() || trail.peekLast().pos().squaredDistanceTo(feet) >= SPACING * SPACING) {
            trail.addLast(new Ember(feet, time + LIFE));
        }
        CoppercaDisplays.particle(world, ParticleTypes.FLAME, feet.x, feet.y + 0.1, feet.z, 2, 0.15, 0.05, 0.15, 0.01);
        if (time % 4 == 0) {
            for (Ember ember : trail) {
                CoppercaDisplays.particle(world, ParticleTypes.FLAME, ember.pos().x, ember.pos().y + 0.1, ember.pos().z, 1, 0.2, 0.05, 0.2, 0.005);
            }
        }
        for (ServerPlayerEntity player : StructureBosses.fighters(world, feet, 32)) {
            for (Ember ember : trail) {
                Vec3d pos = ember.pos();
                if (ember.until() - time <= LIFE - HOT_AFTER && Math.abs(player.getY() - pos.y) < 1.2 && Math.hypot(player.getX() - pos.x, player.getZ() - pos.z) < REACH) {
                    player.damage(world, world.getDamageSources().mobAttack(pigspeare), DAMAGE);
                    break;
                }
            }
        }
    }
}
