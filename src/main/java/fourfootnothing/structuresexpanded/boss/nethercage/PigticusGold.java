package fourfootnothing.structuresexpanded.boss.nethercage;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import org.jetbrains.annotations.Nullable;

// Pigticus's Axe: whatever a player kills with it (swung, or thrown: ThrownAxes) drops 1-4 gold ingots, 0-3 raw gold and 4-8 gold nuggets.
public final class PigticusGold {

    private static final Identifier AXE = Structuresexpanded.id("pigticus_axe"); // its item model

    private PigticusGold() {
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getAttacker() instanceof PlayerEntity) {
                drop(entity, source.getWeaponStack()); // a thrown axe's display has no weapon stack: ThrownAxes calls drop itself
            }
        });
    }

    public static void drop(LivingEntity killed, @Nullable ItemStack weapon) {
        if (weapon == null || !AXE.equals(weapon.get(DataComponentTypes.ITEM_MODEL)) || killed instanceof ArmorStandEntity
                || !(killed.getWorld() instanceof ServerWorld world) || !world.getGameRules().getBoolean(GameRules.DO_MOB_LOOT)) {
            return;
        }
        Random random = killed.getRandom();
        killed.dropStack(world, new ItemStack(Items.GOLD_INGOT, 1 + random.nextInt(4)));
        killed.dropStack(world, new ItemStack(Items.RAW_GOLD, random.nextInt(4))); // 0: an empty stack, not dropped
        killed.dropStack(world, new ItemStack(Items.GOLD_NUGGET, 4 + random.nextInt(5)));
    }
}
