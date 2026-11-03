package fourfootnothing.structuresexpanded.boss.withered;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.entity.projectile.WitherSkullEntity;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

// The Withered's two skulls, hovering left and right of his head: both shoot a wither skull at his target every 5s.
// At 30% they drop down as two netherite wither skeletons (30 HP, double damage, 0.8 size: through 2-tall gaps); then he fires 3 skulls at once, fanned like Multishot.
class WitheredSkulls {

    static final String TAG = "withered_skull"; // the displays (orphan sweep)
    private static final float SIZE = 0.6F;
    private static final double SIDE = 0.75, UP = 0.35, BOB = 0.08;
    private static final float FAN = (float) Math.toRadians(10);
    private static final float GUARD_HEALTH = 30, GUARD_SCALE = 0.8F; // 1.92 tall
    private static final Identifier GUARD_DAMAGE = Structuresexpanded.id("withered_guard_damage");

    static void hover(MobEntity boss, ServerWorld world, WitheredBoss.Fight fight) {
        if (fight.skulls == null) {
            fight.skulls = new UUID[2];
        }
        for (int side = 0; side < 2; side++) {
            Vec3d pos = spot(boss, side);
            Entity display = fight.skulls[side] == null ? null : world.getEntity(fight.skulls[side]);
            if (display instanceof DisplayEntity) {
                display.refreshPositionAndAngles(pos.x, pos.y, pos.z, boss.getHeadYaw() + 180, 0); // the skull item's face points the other way
            } else {
                fight.skulls[side] = CoppercaDisplays.summonItem(world, pos, Items.WITHER_SKELETON_SKULL, TAG, SIZE);
            }
        }
    }

    // Beside his head, bobbing a little.
    private static Vec3d spot(MobEntity boss, int side) {
        double yaw = Math.toRadians(boss.getHeadYaw());
        double offset = side == 0 ? SIDE : -SIDE;
        return new Vec3d(boss.getX() + Math.cos(yaw) * offset, boss.getEyeY() + UP + Math.sin((boss.age + side * 20) * 0.1) * BOB, boss.getZ() + Math.sin(yaw) * offset);
    }

    static void remove(ServerWorld world, WitheredBoss.Fight fight) {
        if (fight.skulls != null) {
            for (UUID skull : fight.skulls) {
                CoppercaDisplays.discard(world, skull);
            }
            fight.skulls = null;
        }
    }

    static void shoot(MobEntity boss, ServerWorld world, WitheredBoss.Fight fight, ServerPlayerEntity target) {
        world.syncWorldEvent(null, WorldEvents.WITHER_SHOOTS, boss.getBlockPos(), 0);
        for (int side = 0; side < 2; side++) {
            Vec3d from = spot(boss, side);
            fire(world, boss, from, target.getBoundingBox().getCenter().subtract(from));
        }
    }

    // Phase 3: three skulls at once from his head, the outer two 10 degrees out.
    static void volley(MobEntity boss, ServerWorld world, ServerPlayerEntity target) {
        Vec3d from = boss.getEyePos();
        Vec3d aim = target.getBoundingBox().getCenter().subtract(from);
        boss.swingHand(Hand.MAIN_HAND);
        world.syncWorldEvent(null, WorldEvents.WITHER_SHOOTS, boss.getBlockPos(), 0);
        CoppercaDisplays.playSound(world, from, "item.crossbow.shoot", 1.5F, 0.6F);
        fire(world, boss, from, aim);
        fire(world, boss, from, aim.rotateY(FAN));
        fire(world, boss, from, aim.rotateY(-FAN));
    }

    private static void fire(ServerWorld world, MobEntity boss, Vec3d from, Vec3d direction) {
        WitherSkullEntity skull = new WitherSkullEntity(world, boss, direction.normalize());
        skull.setOwner(boss);
        skull.setPosition(from.x, from.y, from.z);
        ProjectileUtil.setRotationFromVelocity(skull, 1); // facing its flight from the start (else it turns 20% a tick from facing south)
        skull.lastYaw = skull.getYaw();
        skull.lastPitch = skull.getPitch();
        world.spawnEntity(skull);
    }

    // 30%: each skull becomes a netherite wither skeleton beside him.
    static void split(MobEntity boss, ServerWorld world, WitheredBoss.Fight fight, @Nullable ServerPlayerEntity target) {
        for (int side = 0; side < 2; side++) {
            Vec3d skull = spot(boss, side);
            CoppercaDisplays.particle(world, ParticleTypes.LARGE_SMOKE, skull.x, skull.y, skull.z, 20, 0.2, 0.2, 0.2, 0.02);
            Vec3d feet = new Vec3d(skull.x, boss.getY(), skull.z);
            boolean room = world.isSpaceEmpty(EntityType.WITHER_SKELETON.getDimensions().getBoxAt(feet));
            WitherSkeletonEntity guard = WitheredBoss.spawnSkeleton(world, room ? feet : boss.getPos(), WitheredBoss.GUARD_TAG);
            if (guard == null) {
                continue;
            }
            for (int piece = 0; piece < WitheredBoss.SLOTS.length; piece++) {
                WitheredBoss.gear(guard, piece);
            }
            guard.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(GUARD_HEALTH);
            guard.setHealth(GUARD_HEALTH);
            guard.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(GUARD_SCALE);
            guard.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).overwritePersistentModifier(
                    new EntityAttributeModifier(GUARD_DAMAGE, 1, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            guard.setTarget(target);
        }
        remove(world, fight);
        boss.addCommandTag(WitheredBoss.SPLIT_TAG);
        CoppercaDisplays.playSound(world, boss.getPos(), "entity.wither.ambient", 2F, 0.6F);
    }
}
