package fourfootnothing.structuresexpanded.boss.nethercage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

// Piggy's grab (every 12s): leaps at a player; reaching them it holds them in front of itself, runs them to the nearest wall
// (the cage's edge counts) and slams them into it.
public class PiggyGrab {

    private static final double RANGE = 20;
    private static final int LEAP_TICKS = 25, CARRY_TICKS = 30;
    private static final double LEAP_SPEED = 1.0, LEAP_LIFT = 0.55;
    private static final double CARRY_SPEED = 0.7;
    private static final double HOLD = 1.0;      // how far in front of it the player is held
    private static final double WALL_REACH = 16; // a wall further than this isn't looked for: it runs the way it leapt
    private static final float DAMAGE = 10;      // 5 hearts
    private static final double BOUNCE = 0.5;

    static final class Grab { // kept in its saved fight
        static final Codec<Grab> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("target").forGetter(g -> g.target),
                Codec.INT.fieldOf("ticks").forGetter(g -> g.ticks),
                Codec.BOOL.fieldOf("carrying").forGetter(g -> g.carrying),
                Vec3d.CODEC.fieldOf("direction").forGetter(g -> g.direction)
        ).apply(instance, (target, ticks, carrying, direction) -> {
            Grab g = new Grab(target);
            g.ticks = ticks;
            g.carrying = carrying;
            g.direction = direction;
            return g;
        }));

        final UUID target;
        int ticks;
        boolean carrying;
        Vec3d direction = Vec3d.ZERO; // leap: towards the player, carry: towards the wall

        Grab(UUID target) {
            this.target = target;
        }
    }

    static void start(MobEntity piggy, ServerWorld world, NetherCageBosses.Fight fight) {
        ServerPlayerEntity target = NetherCageBosses.target(piggy, world, RANGE);
        if (target == null) {
            return;
        }
        fight.grabbing = new Grab(target.getUuid());
        CoppercaDisplays.playSound(world, piggy.getPos(), "minecraft:entity.piglin_brute.angry", 1.5F, 1.4F);
        CoppercaDisplays.playSound(world, piggy.getPos(), "minecraft:entity.goat.long_jump", 1.5F, 0.7F);
    }

    // Every tick while Piggy fights; inside = its cage (null outside one).
    static void tick(MobEntity piggy, ServerWorld world, @Nullable Box inside, NetherCageBosses.Fight fight) {
        Grab grab = fight.grabbing;
        if (grab == null) {
            return;
        }
        if (!(world.getPlayerByUuid(grab.target) instanceof ServerPlayerEntity target) || !CoppercaDisplays.isFighter(target)) {
            fight.grabbing = null;
            return;
        }
        if (++grab.ticks > (grab.carrying ? CARRY_TICKS : LEAP_TICKS)) {
            if (grab.carrying) {
                slam(piggy, world, target, grab.direction); // no wall reached: thrown down where they are
            }
            fight.grabbing = null;
            return;
        }
        if (!grab.carrying) {
            leap(piggy, world, grab, target);
        } else if (!carry(piggy, world, grab, target, inside)) {
            fight.grabbing = null;
        }
    }

    private static void leap(MobEntity piggy, ServerWorld world, Grab grab, ServerPlayerEntity target) {
        Vec3d toward = target.getPos().subtract(piggy.getPos()).multiply(1, 0, 1);
        if (toward.lengthSquared() > 1.0E-4) {
            grab.direction = toward.normalize();
        }
        if (piggy.getBoundingBox().expand(0.7).intersects(target.getBoundingBox())) { // got them
            grab.carrying = true;
            grab.ticks = 0;
            grab.direction = wallDirection(world, target, grab.direction);
            CoppercaDisplays.playSound(world, target.getPos(), "minecraft:entity.player.attack.strong", 1.5F, 0.6F);
            return;
        }
        piggy.setVelocity(grab.direction.x * LEAP_SPEED, grab.ticks == 1 ? LEAP_LIFT : piggy.getVelocity().y, grab.direction.z * LEAP_SPEED);
        piggy.velocityModified = true;
        face(piggy, grab.direction);
        CoppercaDisplays.particle(world, ParticleTypes.CLOUD, piggy.getX(), piggy.getY() + 0.2, piggy.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
    }

    // Runs at the wall holding the player in front of it. False once they have been slammed.
    private static boolean carry(MobEntity piggy, ServerWorld world, Grab grab, ServerPlayerEntity target, @Nullable Box inside) {
        Vec3d direction = grab.direction;
        piggy.getNavigation().stop();
        piggy.setVelocity(direction.x * CARRY_SPEED, piggy.getVelocity().y, direction.z * CARRY_SPEED);
        piggy.velocityModified = true;
        face(piggy, direction);
        Vec3d held = piggy.getPos().add(direction.x * HOLD, 0.4, direction.z * HOLD);
        Vec3d ahead = held.add(direction.multiply(0.8));
        boolean blocked = !world.isSpaceEmpty(target, target.getBoundingBox().offset(held.subtract(target.getPos())))
                || wall(world, target, held.add(0, 1, 0), ahead.add(0, 1, 0)) != null;
        if (blocked || piggy.horizontalCollision || inside != null && !inside.contains(ahead.x, inside.minY + 1, ahead.z)) {
            slam(piggy, world, target, direction);
            return false;
        }
        target.networkHandler.requestTeleport(new PlayerPosition(held, Vec3d.ZERO, 0, 0), PositionFlag.ROT); // keeps their view
        target.fallDistance = 0;
        return true;
    }

    private static void slam(MobEntity piggy, ServerWorld world, ServerPlayerEntity target, Vec3d direction) {
        Vec3d at = target.getPos().add(0, 1, 0);
        BlockHitResult hit = wall(world, target, at, at.add(direction.multiply(2)));
        if (hit != null) {
            CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, world.getBlockState(hit.getBlockPos())),
                    hit.getPos().x, hit.getPos().y, hit.getPos().z, 30, 0.3, 0.6, 0.3, 0.1);
        }
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.zombie.attack_iron_door", 1.5F, 0.6F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.player.attack.crit", 1.5F, 0.7F);
        piggy.swingHand(Hand.MAIN_HAND);
        target.timeUntilRegen = 0; // lands even right after one of its melee hits
        target.damage(world, world.getDamageSources().mobAttack(piggy), DAMAGE);
        target.setVelocity(-direction.x * BOUNCE, 0.3, -direction.z * BOUNCE); // off the wall
        target.velocityModified = true;
    }

    // The side (of four) with the nearest wall, else the way it leapt.
    private static Vec3d wallDirection(ServerWorld world, ServerPlayerEntity target, Vec3d fallback) {
        Vec3d from = target.getPos().add(0, 1, 0), best = fallback;
        double nearest = WALL_REACH * WALL_REACH;
        for (int i = 0; i < 4; i++) {
            Vec3d direction = new Vec3d(Math.round(Math.cos(i * Math.PI / 2)), 0, Math.round(Math.sin(i * Math.PI / 2)));
            BlockHitResult hit = wall(world, target, from, from.add(direction.multiply(WALL_REACH)));
            if (hit != null && hit.getPos().squaredDistanceTo(from) < nearest) {
                nearest = hit.getPos().squaredDistanceTo(from);
                best = direction;
            }
        }
        return best;
    }

    @Nullable
    private static BlockHitResult wall(ServerWorld world, ServerPlayerEntity target, Vec3d from, Vec3d to) {
        BlockHitResult hit = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, target));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    private static void face(MobEntity piggy, Vec3d direction) {
        float yaw = (float) (MathHelper.atan2(direction.z, direction.x) * MathHelper.DEGREES_PER_RADIAN) - 90;
        piggy.setYaw(yaw);
        piggy.setBodyYaw(yaw);
        piggy.setHeadYaw(yaw);
    }
}
