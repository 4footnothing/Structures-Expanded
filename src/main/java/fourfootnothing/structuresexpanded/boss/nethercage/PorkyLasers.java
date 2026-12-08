package fourfootnothing.structuresexpanded.boss.nethercage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;


// Porky's fire lasers (every 8s): he stops, four thin lines show where they will go (a cross at a random angle), then four beams of
// fire burn along them: damage + 3s of fire for anyone in a beam.
public class PorkyLasers {

    private static final int WARN = 25, FIRE = 10; // 10 ticks of fire = one hit (hurt cooldown)
    private static final double LENGTH = 16;
    private static final double HEIGHT = 1.0;  // above his feet
    private static final double WIDTH = 0.45;  // a player's box grown by this is what a beam hits
    private static final float DAMAGE = 6;     // 3 hearts
    private static final int FIRE_TICKS = 60;
    private static final DustParticleEffect WARNING = CoppercaDisplays.dust(0xFF7A1A, 0.6F);

    static final class Lasers { // kept in its saved fight
        static final Codec<Lasers> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("angle").forGetter(l -> l.angle),
                Codec.INT.fieldOf("age").forGetter(l -> l.age)
        ).apply(instance, (angle, age) -> {
            Lasers l = new Lasers(angle);
            l.age = age;
            return l;
        }));

        final double angle;
        int age;

        Lasers(double angle) {
            this.angle = angle;
        }
    }

    static void start(MobEntity porky, ServerWorld world, NetherCageBosses.Fight fight) {
        fight.beams = new Lasers(world.getRandom().nextDouble() * Math.PI / 2);
        CoppercaDisplays.playSound(world, porky.getPos(), "minecraft:block.fire.ambient", 2F, 1.6F);
        CoppercaDisplays.playSound(world, porky.getPos(), "minecraft:entity.piglin_brute.angry", 1.5F, 0.6F);
    }

    // Every tick while Porky fights.
    static void tick(MobEntity porky, ServerWorld world, NetherCageBosses.Fight fight) {
        Lasers lasers = fight.beams;
        if (lasers == null) {
            return;
        }
        if (++lasers.age > WARN + FIRE) {
            fight.beams = null;
            return;
        }
        porky.getNavigation().stop(); // he stands still: the lines stay where they were shown
        porky.setVelocity(0, porky.getVelocity().y, 0);
        boolean firing = lasers.age > WARN;
        if (lasers.age == WARN + 1) {
            porky.swingHand(Hand.MAIN_HAND);
            CoppercaDisplays.playSound(world, porky.getPos(), "minecraft:entity.blaze.shoot", 2F, 0.5F);
            CoppercaDisplays.playSound(world, porky.getPos(), "minecraft:item.firecharge.use", 2F, 0.6F);
        }
        Vec3d from = porky.getPos().add(0, HEIGHT, 0);
        for (int i = 0; i < 4; i++) {
            double angle = lasers.angle + i * Math.PI / 2;
            Vec3d to = world.raycast(new RaycastContext(from, from.add(Math.cos(angle) * LENGTH, 0, Math.sin(angle) * LENGTH),
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, porky)).getPos();
            if (!firing) {
                if (lasers.age % 2 == 0) {
                    CoppercaDisplays.line(world, WARNING, from, to, 0.5);
                }
                continue;
            }
            CoppercaDisplays.line(world, ParticleTypes.FLAME, from, to, 0.35);
            for (ServerPlayerEntity player : StructureBosses.fighters(world, from, LENGTH + 2)) {
                Box box = player.getBoundingBox().expand(WIDTH);
                if (box.contains(from) || box.raycast(from, to).isPresent()) {
                    player.damage(world, world.getDamageSources().mobAttack(porky), DAMAGE);
                    player.setOnFireForTicks(FIRE_TICKS);
                }
            }
        }
    }
}
