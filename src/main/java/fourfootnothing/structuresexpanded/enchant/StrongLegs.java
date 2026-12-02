package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

// Strong Legs (leggings; data/structuresexpanded/enchantment/strong_legs.json, dropped by the Mother Spider): nothing slows the wearer.
// Soul sand and honey blocks: full movement efficiency (the enchantment's attribute, vanilla's own soul sand / honey slowdown is lerped by it).
// Cobwebs, sweet berry bushes and powder snow: their slowdown is undone (mixin/entity/EntityMixin.slowMovement). Both run on the client too.
public class StrongLegs {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("strong_legs"));

    public static boolean isWorn(Entity entity) {
        return entity instanceof LivingEntity living && EnchantLevels.level(living.getEquippedStack(EquipmentSlot.LEGS), KEY) > 0;
    }
}
