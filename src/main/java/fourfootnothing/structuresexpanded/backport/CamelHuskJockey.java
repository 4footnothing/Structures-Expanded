package fourfootnothing.structuresexpanded.backport;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;

// Vanilla 1.21.11: 10% of naturally spawned husks with room for a camel husk ride one, a parched sitting behind them (from ZombieEntityMixin).
public final class CamelHuskJockey {

    private CamelHuskJockey() {
    }

    public static void spawned(ZombieEntity husk, ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason) {
        BlockPos pos = husk.getBlockPos();
        if (husk.getType() != EntityType.HUSK || reason != SpawnReason.NATURAL
                || !world.isSpaceEmpty(Backports.CAMEL_HUSK.getSpawnBox(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)) || world.getRandom().nextFloat() >= 0.1F) {
            return;
        }
        // shortcut: vanilla gives an iron spear, which 1.21.8 doesn't have; give it the spear when the mod moves to a version with spears
        husk.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        CamelHuskEntity camel = Backports.CAMEL_HUSK.create(husk.getWorld(), SpawnReason.NATURAL);
        if (camel == null) {
            return;
        }
        camel.setPosition(husk.getX(), husk.getY(), husk.getZ());
        camel.initialize(world, difficulty, reason, null);
        husk.startRiding(camel, true);
        world.spawnEntity(camel);
        ParchedEntity parched = Backports.PARCHED.create(husk.getWorld(), SpawnReason.NATURAL);
        if (parched != null) {
            parched.refreshPositionAndAngles(husk.getX(), husk.getY(), husk.getZ(), husk.getYaw(), 0);
            parched.initialize(world, difficulty, reason, null);
            parched.startRiding(camel, false);
            world.spawnEntityAndPassengers(parched);
        }
    }
}
