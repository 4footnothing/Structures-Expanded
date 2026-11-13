package fourfootnothing.structuresexpanded.boss.nethercage;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Pigticus's helpers (every 10s): two normal piglins with golden swords appear beside him in a puff of flame, angry at his target.
// At most 6 of his are alive at once; they vanish when his fight ends or he falls.
public class PigticusPiglins {

    public static final String TAG = "pigticus_piglin";
    private static final int COUNT = 2, MAX_ALIVE = 6;
    private static final double RANGE = 32;
    private static final double SIDE = 2; // blocks to his left and right
    private static final int ANGRY_TICKS = 600;

    private static final Map<UUID, List<PiglinEntity>> PIGLINS = new HashMap<>();

    static void clear() {
        PIGLINS.clear();
    }

    static void stop(UUID id) {
        List<PiglinEntity> piglins = PIGLINS.remove(id);
        if (piglins == null) {
            return;
        }
        for (PiglinEntity piglin : piglins) {
            if (piglin.isAlive() && piglin.getWorld() instanceof ServerWorld world) {
                CoppercaDisplays.particle(world, ParticleTypes.POOF, piglin.getX(), piglin.getBodyY(0.5), piglin.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
                piglin.discard();
            }
        }
    }

    static void spawn(MobEntity pigticus, ServerWorld world) {
        List<PiglinEntity> piglins = PIGLINS.computeIfAbsent(pigticus.getUuid(), id -> new ArrayList<>());
        piglins.removeIf(piglin -> !piglin.isAlive());
        ServerPlayerEntity target = NetherCageBosses.target(pigticus, world, RANGE);
        Vec3d side = Vec3d.fromPolar(0, pigticus.getBodyYaw() + 90);
        for (int i = 0; i < COUNT && piglins.size() < MAX_ALIVE; i++) {
            Vec3d at = pigticus.getPos().add(side.multiply(i == 0 ? SIDE : -SIDE));
            if (!world.isSpaceEmpty(EntityType.PIGLIN.getDimensions().getBoxAt(at))) {
                at = pigticus.getPos(); // no room beside him: on his spot
            }
            PiglinEntity piglin = EntityType.PIGLIN.create(world, SpawnReason.MOB_SUMMONED);
            if (piglin == null) {
                return;
            }
            piglin.refreshPositionAndAngles(at.x, at.y, at.z, pigticus.getYaw(), 0);
            piglin.addCommandTag(TAG);
            piglin.setImmuneToZombification(true); // also a Pigticus summoned in the overworld
            piglin.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
            piglin.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0);
            if (target != null) { // angry whatever the player wears
                piglin.getBrain().remember(MemoryModuleType.ANGRY_AT, target.getUuid(), ANGRY_TICKS);
                piglin.getBrain().remember(MemoryModuleType.ATTACK_TARGET, target, ANGRY_TICKS);
            }
            world.spawnEntity(piglin);
            piglins.add(piglin);
            CoppercaDisplays.particle(world, ParticleTypes.FLAME, at.x, at.y + 1, at.z, 20, 0.3, 0.6, 0.3, 0.05);
            CoppercaDisplays.particle(world, ParticleTypes.LARGE_SMOKE, at.x, at.y + 1, at.z, 8, 0.3, 0.6, 0.3, 0.02);
        }
        CoppercaDisplays.playSound(world, pigticus.getPos(), "minecraft:entity.piglin.angry", 2F, 0.8F);
        CoppercaDisplays.playSound(world, pigticus.getPos(), "minecraft:item.firecharge.use", 1.5F, 0.8F);
    }
}
