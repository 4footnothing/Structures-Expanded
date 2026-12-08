package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.entity.Entity;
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
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Phase 5: a copy of the Illusioner stands under every arm left except its own (also phase 3's spinning decoys). Copies can't be
// hurt; a player's hit makes one vanish in a puff (under an arm it comes back 5s later). They don't move or attack. Never saved with their
// chunk (EntityMixin): a saved fight makes its copies again (restore); old leftovers are removed when they load.
final class IllusionerClones {

    static final String TAG = "illusioner_clone";
    private static final int RETURN = 100, SWAP_BACK = 20;

    static final class Clones {
        static final Codec<Clones> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.listOf().fieldOf("arms").forGetter(c -> List.copyOf(c.byArm.keySet())),
                Codec.INT.listOf().fieldOf("gone").forGetter(c -> List.copyOf(c.gone.keySet())),
                Codec.INT.listOf().fieldOf("back_in").forGetter(c -> List.copyOf(c.gone.values()))
        ).apply(instance, (arms, gone, backIn) -> {
            Clones c = new Clones();
            arms.forEach(arm -> c.byArm.put(arm, null)); // copies made again (restore)
            for (int i = 0; i < Math.min(gone.size(), backIn.size()); i++) {
                c.gone.put(gone.get(i), backIn.get(i));
            }
            return c;
        }));

        final Map<Integer, UUID> byArm = new LinkedHashMap<>();
        final Map<Integer, Integer> gone = new LinkedHashMap<>(); // arm -> ticks until its copy comes back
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
                            if (entity.getUuid().equals(entry.getValue())) {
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

    // Read from a save: a copy again under every arm that had one.
    static void restore(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Clones clones = fight.arms.clones;
        for (int index : List.copyOf(clones.byArm.keySet())) {
            clones.byArm.remove(index);
            IllusionerArms.Arm arm = fight.arms.arms.get(index);
            if (arm.alive && index != fight.arms.guard) {
                spawn(world, boss, clones, arm);
            }
        }
    }

    // A copy, decoy or afterimage (never saved with its chunk).
    static boolean isCopy(Entity entity) {
        return entity.getCommandTags().contains(TAG);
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

    // It moved from one hand to another: the copy at the new one goes, the one it left gets its copy back a moment later.
    static void moveTo(ServerWorld world, Clones clones, int from, int to) {
        UUID copy = clones.byArm.remove(to);
        if (copy != null && world.getEntity(copy) != null) {
            world.getEntity(copy).discard();
        }
        clones.gone.remove(to);
        if (from >= 0 && from != to) {
            clones.gone.put(from, SWAP_BACK);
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
        IllusionerEntity copy = copy(world, boss, arm.stand, IllusionerArms.yawToMiddle(arm));
        if (copy != null) {
            clones.byArm.put(arm.index, copy.getUuid());
        }
    }

    // A still, harmless copy of it here (also the phase 3 decoys, IllusionerDecoys).
    static IllusionerEntity copy(ServerWorld world, MobEntity boss, Vec3d at, float yaw) {
        IllusionerEntity copy = blank(world, at, yaw);
        if (copy == null) {
            return null;
        }
        copy.setCustomName(boss.getCustomName());
        copy.setCustomNameVisible(boss.isCustomNameVisible());
        world.spawnEntity(copy);
        poof(world, at);
        return copy;
    }

    // An illusioner standing still here with a bow, not spawned yet (copies, decoys, dash afterimages): no AI, never a raid captain,
    // tagged so leftovers go when they load.
    static IllusionerEntity blank(ServerWorld world, Vec3d at, float yaw) {
        IllusionerEntity copy = EntityType.ILLUSIONER.create(world, mob -> {}, BlockPos.ofFloored(at), SpawnReason.MOB_SUMMONED, false, false);
        if (copy == null) {
            return null;
        }
        copy.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0);
        copy.setHeadYaw(yaw);
        copy.setBodyYaw(yaw);
        copy.setAiDisabled(true);
        copy.setPatrolLeader(false); // created like a natural one: 6% would be a raid captain with the ominous banner
        copy.equipStack(EquipmentSlot.HEAD, ItemStack.EMPTY);
        copy.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        copy.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0);
        copy.addCommandTag(TAG);
        return copy;
    }

    static List<MobEntity> copies(ServerWorld world, Clones clones) {
        List<MobEntity> copies = new ArrayList<>();
        if (clones != null) {
            clones.byArm.values().forEach(id -> {
                if (id != null && world.getEntity(id) instanceof MobEntity copy) {
                    copies.add(copy);
                }
            });
        }
        return copies;
    }

    static void poof(ServerWorld world, Vec3d at) {
        CoppercaDisplays.particle(world, ParticleTypes.CLOUD, at.x, at.y + 1, at.z, 16, 0.3, 0.7, 0.3, 0.04);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 1, at.z, 12, 0.3, 0.7, 0.3, 0.04);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.illusioner.mirror_move", 1.2F, 1.1F);
    }

    static void clear(ServerWorld world, Clones clones) {
        clones.byArm.values().forEach(id -> {
            if (id != null && world.getEntity(id) != null) {
                world.getEntity(id).discard();
            }
        });
        clones.byArm.clear();
        clones.gone.clear();
    }
}
