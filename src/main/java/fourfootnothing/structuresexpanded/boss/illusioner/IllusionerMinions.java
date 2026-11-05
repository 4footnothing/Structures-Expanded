package fourfootnothing.structuresexpanded.boss.illusioner;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.EvokerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

// Evokers of the Illusioner's scout party called into its fight (2 in phase 2, 4 more in phases 3 and 5): its banner, vanilla vexes
// (no strays), all in one scout group so they don't fight each other. Kept on the circle, frozen during its phase changes; gone (with
// their vexes) when the fight ends.
final class IllusionerMinions {

    static final String TAG = "illusioner_minion";

    static String newGroup(ServerWorld world) {
        return ScoutParties.newGroup(world);
    }

    static void spawn(ServerWorld world, IllusionerBoss.Fight fight, int count) {
        Random random = world.getRandom();
        PupilArena arena = fight.arena;
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = 8 + random.nextDouble() * (arena.radius - 14);
            Vec3d spot = arena.surface(arena.centre.x + Math.cos(angle) * distance, arena.centre.z + Math.sin(angle) * distance);
            EvokerEntity evoker = EntityType.EVOKER.create(world, mob -> {}, BlockPos.ofFloored(spot), SpawnReason.MOB_SUMMONED, true, false);
            if (evoker == null) {
                continue;
            }
            evoker.addCommandTag(TAG);
            evoker.addCommandTag(fight.group);
            evoker.addCommandTag(ScoutParties.ILLUSIONER_TAG);
            ItemStack.CODEC.parse(world.getRegistryManager().getOps(JsonOps.INSTANCE), JsonParser.parseString(ScoutParties.ILLUSIONER_BANNER)).result()
                    .ifPresent(banner -> evoker.equipStack(EquipmentSlot.HEAD, banner));
            evoker.setTarget(IllusionerBoss.target(world, evoker, fight));
            world.spawnEntity(evoker);
            CoppercaDisplays.particle(world, ParticleTypes.CLOUD, spot.x, spot.y + 1, spot.z, 20, 0.4, 0.8, 0.4, 0.05);
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, spot.x, spot.y + 1, spot.z, 20, 0.4, 0.8, 0.4, 0.05);
            CoppercaDisplays.playSound(world, spot, "minecraft:entity.evoker.prepare_summon", 2F, 0.8F);
        }
    }

    // Every 10 ticks: its evokers and their strays stay on the circle.
    static void tick(ServerWorld world, IllusionerBoss.Fight fight) {
        if (fight.age % 10 != 0) {
            return;
        }
        for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, fight.arena.box().expand(0, 200, 0),
                mob -> mob.isAlive() && mob.getCommandTags().contains(fight.group))) {
            IllusionerBoss.keepInside(mob, fight.arena);
        }
    }

    // Its phase changes: everything of its group stands still (and moves again after).
    static void pause(ServerWorld world, IllusionerBoss.Fight fight, boolean paused) {
        for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, fight.arena.box().expand(0, 200, 0), mob -> mob.isAlive() && mob.getCommandTags().contains(fight.group))) {
            mob.setAiDisabled(paused);
            if (paused) {
                mob.getNavigation().stop();
                mob.setVelocity(net.minecraft.util.math.Vec3d.ZERO);
            }
        }
    }

    static void clear(ServerWorld world, IllusionerBoss.Fight fight) {
        world.getEntitiesByClass(net.minecraft.entity.mob.VexEntity.class, fight.arena.box().expand(0, 200, 0), vex -> true).forEach(net.minecraft.entity.Entity::discard);
        world.getEntitiesByClass(MobEntity.class, fight.arena.box().expand(0, 200, 0), mob -> mob.getCommandTags().contains(fight.group))
                .forEach(mob -> {
                    CoppercaDisplays.particle(world, ParticleTypes.CLOUD, mob.getX(), mob.getY() + 1, mob.getZ(), 10, 0.3, 0.6, 0.3, 0.03);
                    mob.discard();
                });
    }
}
