package fourfootnothing.structuresexpanded.enchant;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;

import java.util.List;

// Level lookups by key (no registry access needed).
public final class EnchantLevels {

    public static final List<EquipmentSlot> ARMOUR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    public static int level(ItemStack stack, RegistryKey<Enchantment> key) {
        for (Object2IntMap.Entry<RegistryEntry<Enchantment>> entry : stack.getEnchantments().getEnchantmentEntries()) {
            if (entry.getKey().matchesKey(key)) {
                return entry.getIntValue();
            }
        }
        return 0;
    }

    // Worn armour pieces carrying the enchantment.
    public static int pieces(LivingEntity entity, RegistryKey<Enchantment> key) {
        int pieces = 0;
        for (EquipmentSlot slot : ARMOUR) {
            if (level(entity.getEquippedStack(slot), key) > 0) {
                pieces++;
            }
        }
        return pieces;
    }
}
