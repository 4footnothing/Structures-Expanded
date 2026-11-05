package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.IllusionerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Phase 5: a copy of the Illusioner stands under every arm left except its own. Copies can't be hurt; a player's hit makes one
// vanish in a puff and come back 5s later. They don't move or attack. Left over after a restart: removed when they load.
final class IllusionerClones {

    static final String TAG = "illusioner_clone";
    private static final int RETURN = 100;

    static final class Clones {
        final Map<Integer, UUID> byArm = new HashMap<>();
        final Map<Integer, Integer> gone = new HashMap<>(); // arm -> ticks until its copy comes back
    }

    static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!entity.getCommandTags().contains(TAG) || !(entity.getWorld() instanceof ServerWorld world)) {
                return true;
            }
            if (source.getAttacker() instanceof PlayerEntity) {
                for (IllusionerBoss.Fight fight : IllusionerBoss.fights()) {
                    if (fight.arms != null && fight.arms.clones != null) {
                        fight.arms.clones.byArm.entrySet().removeIf(entry -> {
                            if (entry.getValue().equals(entity.getUuid())) {
                                fight.arms.clones.gone.put(entry.getKey(), RETURN);
                                return true;
                            }
                            return false;
                        });
                    }
                }
                poof(world, entity.getPos());
                entity.discard();
            }
            return false;
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity.getCommandTags().contains(TAG) && IllusionerBoss.fights().stream().noneMatch(fight -> fight.world == world)) {
                world.getServer().execute(entity::discard); // not while it's still being added
            }
        });
    }

    // A copy under every standing arm but the guard's (they all come back).
    static void layout(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Clones clones = fight.arms.clones;
        clear(world, clones);
        for (IllusionerArms.Arm arm : IllusionerArms.standing(fight.arms)) {
            if (arm.index != fight.arms.guard) {
                spawn(world, boss, clones, arm);
            }
        }
    }

    // Copies that vanished come back.
    static void tick(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Clones clones = fight.arms.clones;
        List<Integer> back = new ArrayList<>();
        clones.gone.replaceAll((arm, ticks) -> ticks - 1);
        clones.gone.forEach((arm, ticks) -> {
            if (ticks <= 0) {
                back.add(arm);
            }
        });
        for (int index : back) {
            clones.gone.remove(index);
            IllusionerArms.Arm arm = fight.arms.arms.get(index);
            if (arm.alive && index != fight.arms.guard) {
                spawn(world, boss, clones, arm);
            }
        }
    }

    private static void spawn(ServerWorld world, MobEntity boss, Clones clones, IllusionerArms.Arm arm) {
        IllusionerEntity copy = EntityType.ILLUSIONER.create(world, mob -> {}, BlockPos.ofFloored(arm.stand), SpawnReason.MOB_SUMMONED, false, false);
        if (copy == null) {
            return;
        }
        copy.refreshPositionAndAngles(arm.stand.x, arm.stand.y, arm.stand.z, IllusionerArms.yawToMiddle(arm), 0);
        copy.setHeadYaw(IllusionerArms.yawToMiddle(arm));
        copy.setBodyYaw(IllusionerArms.yawToMiddle(arm));
        copy.setAiDisabled(true);
        copy.setCustomName(boss.getCustomName());
        copy.setCustomNameVisible(boss.isCustomNameVisible());
        copy.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        copy.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0);
        copy.addCommandTag(TAG);
        world.spawnEntity(copy);
        clones.byArm.put(arm.index, copy.getUuid());
        poof(world, arm.stand);
    }

    static List<MobEntity> copies(ServerWorld world, Clones clones) {
        List<MobEntity> copies = new ArrayList<>();
        if (clones != null) {
            clones.byArm.values().forEach(id -> {
                if (world.getEntity(id) instanceof MobEntity copy) {
                    copies.add(copy);
                }
            });
        }
        return copies;
    }

    private static void poof(ServerWorld world, Vec3d at) {
        CoppercaDisplays.particle(world, ParticleTypes.CLOUD, at.x, at.y + 1, at.z, 16, 0.3, 0.7, 0.3, 0.04);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 1, at.z, 12, 0.3, 0.7, 0.3, 0.04);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.illusioner.mirror_move", 1.2F, 1.1F);
    }

    static void clear(ServerWorld world, Clones clones) {
        clones.byArm.values().forEach(id -> {
            if (world.getEntity(id) != null) {
                world.getEntity(id).discard();
            }
        });
        clones.byArm.clear();
        clones.gone.clear();
    }
}
