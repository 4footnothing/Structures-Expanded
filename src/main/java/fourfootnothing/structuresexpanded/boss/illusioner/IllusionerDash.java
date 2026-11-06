package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.IllusionerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Phases 1-4, every 5-11s with a player within 12: it dashes 9-13 blocks away from them in 6 ticks, leaving a trail of still copies of
// itself (afterimages, one a tick, cyan and violet sparks) that vanish one after another from the far end. Also how it gets to the
// middle for the phase 2 pillar (IllusionerPillar) and phase 4's change.
final class IllusionerDash {

    static final int TICKS = 6;
    private static final int FIRST = 140, MIN_GAP = 100, MAX_GAP = 220, TRAIL_LINGER = 3, TRAIL_GAP = 2;
    private static final double NEAR = 12, MIN_DISTANCE = 9, MAX_DISTANCE = 13, MARGIN = 4;
    private static final DustParticleEffect CYAN = CoppercaDisplays.dust(0x35E8FF, 1.2F), VIOLET = CoppercaDisplays.dust(0xB04CFF, 1.2F);

    static final class Dash {
        final Vec3d from, to;
        final float yaw;
        int age;

        Dash(Vec3d from, Vec3d to, float yaw) {
            this.from = from;
            this.to = to;
            this.yaw = yaw;
        }
    }

    private record Ghost(ServerWorld world, UUID id, long until) {
    }

    private static final List<Ghost> GHOSTS = new ArrayList<>();

    static int firstDelay() {
        return FIRST;
    }

    // Phases 1-4: away from its target now and then (a 'dashIn' countdown in the fight).
    static void maybe(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, @Nullable ServerPlayerEntity target) {
        if (--fight.dashIn > 0 || target == null) {
            return;
        }
        Random random = world.getRandom();
        if (boss.distanceTo(target) > NEAR) {
            fight.dashIn = 20; // nobody close: look again in a second
            return;
        }
        fight.dashIn = MIN_GAP + random.nextInt(MAX_GAP - MIN_GAP + 1);
        Vec3d away = boss.getPos().subtract(target.getPos()).multiply(1, 0, 1);
        double base = away.lengthSquared() < 1e-4 ? random.nextDouble() * 2 * Math.PI : Math.atan2(away.z, away.x);
        for (int attempt = 0; attempt < 6; attempt++) { // straight away first, then wider angles
            double angle = base + (random.nextDouble() - 0.5) * (1.2 + attempt * 0.5);
            double distance = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
            Vec3d to = IllusionerBoss.inside(fight.arena, boss.getPos().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance), MARGIN);
            if (to.distanceTo(boss.getPos()) > 4 && world.isSpaceEmpty(boss, boss.getBoundingBox().offset(to.subtract(boss.getPos())))) {
                start(world, boss, fight, to);
                return;
            }
        }
    }

    static void start(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, Vec3d to) {
        Vec3d from = boss.getPos();
        float yaw = (float) Math.toDegrees(Math.atan2(to.z - from.z, to.x - from.x)) - 90;
        fight.dash = new Dash(from, to, yaw);
        CoppercaDisplays.playSound(world, from, "minecraft:entity.illusioner.mirror_move", 2.5F, 1.3F);
        CoppercaDisplays.playSound(world, from, "minecraft:entity.breeze.wind_burst", 1.5F, 1.6F);
    }

    // Every tick of a fight: moves a dash on (it's done when the countdown runs out).
    static void tick(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Dash dash = fight.dash;
        if (dash == null) {
            return;
        }
        dash.age++;
        Vec3d before = boss.getPos();
        ghost(world, boss, before, dash.yaw, TICKS - dash.age + TRAIL_LINGER + (dash.age - 1) * TRAIL_GAP); // all gone 3 + 2 a copy after it stops
        Vec3d at = dash.from.lerp(dash.to, CoppercaDisplays.easeOut(dash.age / (double) TICKS));
        boss.refreshPositionAndAngles(at.x, at.y, at.z, dash.yaw, 0);
        boss.setHeadYaw(dash.yaw);
        boss.setBodyYaw(dash.yaw);
        boss.setVelocity(Vec3d.ZERO);
        boss.getNavigation().stop();
        CoppercaDisplays.line(world, dash.age % 2 == 0 ? CYAN : VIOLET, before.add(0, 1, 0), at.add(0, 1, 0), 0.5);
        if (dash.age >= TICKS) {
            fight.dash = null;
            CoppercaDisplays.particle(world, CYAN, at.x, at.y + 1, at.z, 12, 0.3, 0.7, 0.3, 0);
        }
    }

    // A still copy where it just was, gone after 'life' ticks (the first copies, at the far end, go first).
    private static void ghost(ServerWorld world, MobEntity boss, Vec3d at, float yaw, int life) {
        IllusionerEntity copy = EntityType.ILLUSIONER.create(world, mob -> {}, BlockPos.ofFloored(at), SpawnReason.MOB_SUMMONED, false, false);
        if (copy == null) {
            return;
        }
        copy.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0);
        copy.setHeadYaw(yaw);
        copy.setBodyYaw(yaw);
        copy.setAiDisabled(true);
        copy.setNoGravity(true);
        copy.setSilent(true);
        copy.setInvulnerable(true);
        copy.setPatrolLeader(false);
        copy.equipStack(EquipmentSlot.HEAD, ItemStack.EMPTY);
        copy.equipStack(EquipmentSlot.MAINHAND, boss.getMainHandStack().isEmpty() ? ItemStack.EMPTY : new ItemStack(Items.BOW));
        copy.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0);
        copy.addCommandTag(IllusionerClones.TAG); // removed on load when no fight runs
        world.spawnEntity(copy);
        GHOSTS.add(new Ghost(world, copy.getUuid(), world.getTime() + Math.max(1, life)));
        CoppercaDisplays.particle(world, VIOLET, at.x, at.y + 1, at.z, 4, 0.25, 0.6, 0.25, 0);
    }

    // Afterimages whose time is up (every tick per world, IllusionerBoss.tickWorld).
    static void tickWorld(ServerWorld world) {
        GHOSTS.removeIf(ghost -> {
            if (ghost.world != world || world.getTime() < ghost.until) {
                return false;
            }
            if (world.getEntity(ghost.id) != null) {
                CoppercaDisplays.particle(world, CYAN, world.getEntity(ghost.id).getX(), world.getEntity(ghost.id).getY() + 1, world.getEntity(ghost.id).getZ(), 3, 0.2, 0.5, 0.2, 0);
                world.getEntity(ghost.id).discard();
            }
            return true;
        });
    }

    static void clearAll() {
        GHOSTS.clear(); // left over copies are removed when they load (IllusionerClones)
    }

    // Standing spot on the arena's middle.
    static Vec3d middle(PupilArena arena) {
        return arena.surface(arena.centre.x, arena.centre.z);
    }
}
