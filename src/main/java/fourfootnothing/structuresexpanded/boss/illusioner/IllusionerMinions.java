package fourfootnothing.structuresexpanded.boss.illusioner;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.scout.ScoutEvoker;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import fourfootnothing.structuresexpanded.mixin.entity.PersistentProjectileAccessor;
import net.minecraft.entity.mob.EvokerEntity;
import net.minecraft.entity.mob.StrayEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.util.math.Box;
import net.minecraft.entity.mob.VexEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Evokers of the Illusioner's scout party called into its fight (2 in phase 2, 4 more in phase 3, one out of each hand broken in phase 5):
// its banner, all in one scout group so they don't fight each other. They drop no totem. All their fangs bite; the phase 2-3 ones' vexes
// vanish as they appear, phase 5's summon one stray a cast (ScoutEvoker). Kept on the circle, frozen during its
// phase changes; gone when the fight ends.
final class IllusionerMinions {

    static final String TAG = "illusioner_minion";
    private static final int STRAY_ARROW_TICKS = 60;

    private record Pending(ServerWorld world, UUID id, long at) {
    }

    private static final List<Pending> PENDING = new ArrayList<>(); // loaded evokers, checked a little later (their Illusioner may load after them)
    private static final int LEFTOVER_CHECK = 100;
    private static final double LEFTOVER_RANGE = 96;

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            Entity owner = entity instanceof VexEntity vex ? vex.getOwner() : null; // fangs always bite
            if (owner != null && owner.getCommandTags().contains(TAG) && !owner.getCommandTags().contains(ScoutEvoker.TAG)) { // stray evokers: vexes become strays
                world.getServer().execute(entity::discard); // not while it's still being added
            } else if (entity.getCommandTags().contains(TAG)) {
                PENDING.add(new Pending(world, entity.getUuid(), world.getTime() + LEFTOVER_CHECK));
            }
        });
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (context.get(LootContextParameters.THIS_ENTITY) instanceof EvokerEntity evoker && evoker.getCommandTags().contains(TAG)) {
                drops.removeIf(stack -> stack.isOf(Items.TOTEM_OF_UNDYING));
            }
        });
    }

    // Evokers whose fight is over (it ended while they were unloaded), checked once an Illusioner near has loaded (it puts its fight back
    // as it does); with none near they're checked again later. Their strays are let go (BossSaves) and despawn like any.
    static void tickWorld(ServerWorld world) {
        List<Pending> again = new ArrayList<>();
        PENDING.removeIf(pending -> {
            if (pending.world() != world || world.getTime() < pending.at()) {
                return false;
            }
            if (world.getEntity(pending.id()) instanceof MobEntity evoker && evoker.isAlive()) {
                List<MobEntity> near = world.getEntitiesByClass(MobEntity.class, evoker.getBoundingBox().expand(LEFTOVER_RANGE, 256, LEFTOVER_RANGE),
                        boss -> IllusionerBoss.isIllusioner(boss) && boss.isAlive());
                if (near.isEmpty()) {
                    again.add(new Pending(world, pending.id(), world.getTime() + LEFTOVER_CHECK));
                } else if (near.stream().map(IllusionerBoss::group).noneMatch(group -> group != null && evoker.getCommandTags().contains(group))) {
                    evoker.discard();
                }
            }
            return true;
        });
        PENDING.addAll(again);
    }

    static void clearAll() {
        PENDING.clear();
    }

    // Strays' arrows go 3s after landing, so they don't pile up on the arena.
    static void clearStrayArrows(ServerWorld world, PupilArena arena) {
        Box box = new Box(arena.centre.x - arena.radius, arena.floorY - 2, arena.centre.z - arena.radius, arena.centre.x + arena.radius, arena.floorY + 60, arena.centre.z + arena.radius);
        world.getEntitiesByClass(PersistentProjectileEntity.class, box, arrow -> arrow.getOwner() instanceof StrayEntity
                && ((PersistentProjectileAccessor) arrow).structuresexpanded$inGroundTime() >= STRAY_ARROW_TICKS).forEach(Entity::discard);
    }

    static String newGroup(ServerWorld world) {
        return ScoutParties.newGroup(world);
    }

    static void spawn(ServerWorld world, IllusionerBoss.Fight fight, int count) {
        Random random = world.getRandom();
        PupilArena arena = fight.arena;
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = 8 + random.nextDouble() * (arena.radius - 14);
            spawn(world, fight, arena.surface(arena.centre.x + Math.cos(angle) * distance, arena.centre.z + Math.sin(angle) * distance), false);
        }
    }

    // Phase 5: one that summons strays, out of a broken hand.
    static void spawnStrayEvoker(ServerWorld world, IllusionerBoss.Fight fight, Vec3d spot) {
        spawn(world, fight, spot, true);
    }

    private static void spawn(ServerWorld world, IllusionerBoss.Fight fight, Vec3d spot, boolean strays) {
        EvokerEntity evoker = EntityType.EVOKER.create(world, mob -> {}, BlockPos.ofFloored(spot), SpawnReason.MOB_SUMMONED, true, false);
        if (evoker == null) {
            return;
        }
        evoker.setPatrolLeader(false); // no ominous banner
        evoker.addCommandTag(TAG);
        evoker.addCommandTag(fight.group);
        if (strays) {
            evoker.addCommandTag(ScoutEvoker.TAG);
            evoker.addCommandTag(ScoutEvoker.ONE_STRAY_TAG);
        }
        ItemStack.CODEC.parse(world.getRegistryManager().getOps(JsonOps.INSTANCE), JsonParser.parseString(ScoutParties.ILLUSIONER_BANNER)).result()
                .ifPresent(banner -> evoker.equipStack(EquipmentSlot.HEAD, banner));
        evoker.setTarget(IllusionerBoss.target(world, evoker, fight));
        world.spawnEntity(evoker);
        CoppercaDisplays.particle(world, ParticleTypes.CLOUD, spot.x, spot.y + 1, spot.z, 20, 0.4, 0.8, 0.4, 0.05);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, spot.x, spot.y + 1, spot.z, 20, 0.4, 0.8, 0.4, 0.05);
        CoppercaDisplays.playSound(world, spot, "minecraft:entity.evoker.prepare_summon", 2F, 0.8F);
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
