package fourfootnothing.structuresexpanded.boss.nethercage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;


// Pigticus's axe slam (every 8s): a strip of floor from him towards his target is marked for a second, then he slams his axe
// down and the strip's blocks jump up and drop back in a wave running away from him; anyone on a row as it jumps is hurt and tossed.
public class PigticusRipple {

    private static final double RANGE = 24;
    private static final int WARN = 20;
    private static final int LENGTH = 12, HALF_WIDTH = 1; // rows, and blocks each side of the middle line (3 wide)
    private static final int ROW_TICKS = 1;               // the wave moves a row every this many ticks
    private static final float DAMAGE = 8;                // 4 hearts
    private static final double TOSS = 0.7;
    private static final DustParticleEffect WARNING = CoppercaDisplays.dust(0xFF3A1A, 0.8F);

    static final class Ripple { // kept in its saved fight
        static final Codec<Ripple> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("from").forGetter(r -> r.from),
                Vec3d.CODEC.fieldOf("direction").forGetter(r -> r.direction),
                Codec.INT.fieldOf("age").forGetter(r -> r.age)
        ).apply(instance, (from, direction, age) -> {
            Ripple r = new Ripple(from, direction);
            r.age = age;
            return r;
        }));

        final Vec3d from, direction, side;
        int age;

        Ripple(Vec3d from, Vec3d direction) {
            this.from = from;
            this.direction = direction;
            this.side = new Vec3d(-direction.z, 0, direction.x);
        }

        // Middle of the cell in this row (1 = the first in front of him), across = -HALF_WIDTH..HALF_WIDTH.
        Vec3d cell(int row, int across) {
            return from.add(direction.multiply(row + 0.5)).add(side.multiply(across));
        }
    }

    static void start(MobEntity pigticus, ServerWorld world, NetherCageBosses.Fight fight) {
        ServerPlayerEntity target = NetherCageBosses.target(pigticus, world, RANGE);
        if (target == null) {
            return;
        }
        Vec3d toward = target.getPos().subtract(pigticus.getPos()).multiply(1, 0, 1);
        fight.wave = new Ripple(pigticus.getPos(), toward.lengthSquared() < 1.0E-4 ? new Vec3d(1, 0, 0) : toward.normalize());
        CoppercaDisplays.playSound(world, pigticus.getPos(), "minecraft:entity.piglin_brute.angry", 1.5F, 0.5F);
    }

    // Every tick while Pigticus fights.
    static void tick(MobEntity pigticus, ServerWorld world, NetherCageBosses.Fight fight) {
        Ripple ripple = fight.wave;
        if (ripple == null) {
            return;
        }
        int age = ++ripple.age;
        if (age <= WARN) {
            pigticus.getNavigation().stop(); // he winds up where the strip starts
            pigticus.setVelocity(0, pigticus.getVelocity().y, 0);
            if (age % 3 == 1) { // where it will land
                for (int row = 1; row <= LENGTH; row++) {
                    for (int across = -HALF_WIDTH; across <= HALF_WIDTH; across++) {
                        Vec3d cell = ripple.cell(row, across);
                        CoppercaDisplays.particle(world, WARNING, cell.x, cell.y + 0.15, cell.z, 1, 0.25, 0, 0.25, 0);
                    }
                }
            }
            return;
        }
        if (age == WARN + 1) {
            pigticus.swingHand(Hand.MAIN_HAND);
            world.syncWorldEvent(WorldEvents.SMASH_ATTACK, pigticus.getSteppingPos(), 750);
            CoppercaDisplays.playSound(world, ripple.from, "minecraft:item.mace.smash_ground_heavy", 2F, 0.7F);
        }
        int row = (age - WARN - 1) / ROW_TICKS + 1; // the row jumping this tick
        if (row > LENGTH) {
            fight.wave = null;
            return;
        }
        if ((age - WARN - 1) % ROW_TICKS != 0) {
            return;
        }
        for (int across = -HALF_WIDTH; across <= HALF_WIDTH; across++) {
            Vec3d cell = ripple.cell(row, across);
            BlockPos ground = RaverphalasRoar.pop(world, BlockPos.ofFloored(cell), 1);
            if (ground != null) {
                CoppercaDisplays.particle(world, ParticleTypes.LAVA, cell.x, ground.getY() + 1.1, cell.z, 1, 0.2, 0, 0.2, 0);
            }
        }
        Vec3d middle = ripple.cell(row, 0);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, middle, HALF_WIDTH + 3)) {
            Vec3d offset = player.getPos().subtract(middle);
            if (Math.abs(offset.dotProduct(ripple.direction)) <= 0.9 && Math.abs(offset.dotProduct(ripple.side)) <= HALF_WIDTH + 0.8 && Math.abs(offset.y) < 2.5) {
                player.damage(world, world.getDamageSources().mobAttack(pigticus), DAMAGE);
                player.setVelocity(player.getVelocity().x, TOSS, player.getVelocity().z);
                player.velocityModified = true;
            }
        }
    }
}
