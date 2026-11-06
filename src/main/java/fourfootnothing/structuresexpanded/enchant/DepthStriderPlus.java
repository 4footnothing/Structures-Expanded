package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

// Depth Strider above III (IV from an anvil with Olympic Swimmer, X from Going In For A Quick Dip): vanilla's water movement efficiency
// stops at III, so each level above adds +30% movement speed while in water (swimming speed follows movement speed at full efficiency).
public final class DepthStriderPlus {

    private static final Identifier BOOST = Structuresexpanded.id("depth_strider_plus");
    private static final int VANILLA_MAX = 3;
    private static final double PER_LEVEL = 0.3;

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                EntityAttributeInstance speed = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
                if (speed == null) {
                    continue;
                }
                int extra = EnchantLevels.level(player.getEquippedStack(EquipmentSlot.FEET), Enchantments.DEPTH_STRIDER) - VANILLA_MAX;
                double amount = extra > 0 && player.isTouchingWater() ? extra * PER_LEVEL : 0;
                EntityAttributeModifier current = speed.getModifier(BOOST);
                if (current != null && current.value() == amount) {
                    continue;
                }
                speed.removeModifier(BOOST);
                if (amount > 0) {
                    speed.addTemporaryModifier(new EntityAttributeModifier(BOOST, amount, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                }
            }
        });
    }
}
