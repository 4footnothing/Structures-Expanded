package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

// Deflection (chestplates only, works alongside Protection; data/structuresexpanded/enchantment/deflection.json).
// Projectiles bounce off the wearer behind a totem, like Alexnoseder (EntityMixin); the wearer's own first-person
// view hides that totem (EntityRenderDispatcherMixin) and only hears the block.
public class Deflection {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("deflection"));

    public static boolean isWorn(LivingEntity entity) {
        return entity.getEquippedStack(EquipmentSlot.CHEST).getEnchantments().getEnchantments().stream()
                .anyMatch(enchantment -> enchantment.matchesKey(KEY));
    }
}
