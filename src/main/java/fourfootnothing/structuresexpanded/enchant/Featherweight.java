package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

// Featherweight (boots only; data/structuresexpanded/enchantment/featherweight.json): walk on powder snow like leather boots (PowderSnowBlockMixin).
// Only from the evoker of the Illusioner's scout party (ScoutEvoker).
public class Featherweight {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("featherweight"));

    public static boolean isWorn(Entity entity) {
        return entity instanceof LivingEntity living && living.getEquippedStack(EquipmentSlot.FEET).getEnchantments().getEnchantments().stream()
                .anyMatch(enchantment -> enchantment.matchesKey(KEY));
    }
}
