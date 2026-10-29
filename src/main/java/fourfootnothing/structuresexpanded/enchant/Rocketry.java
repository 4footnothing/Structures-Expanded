package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import org.jetbrains.annotations.Nullable;

// Rocketry (elytra, I; data/structuresexpanded/enchantment/rocketry.json): firework rockets boost a gliding wearer twice as hard
// (FireworkRocketEntityMixin, both sides). Book: Mile High Club (reward), then crafted.
public class Rocketry {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("rocketry"));
    public static final double BOOST = 2;

    public static double boost(@Nullable LivingEntity shooter) {
        return shooter != null && shooter.isGliding() && EnchantLevels.level(shooter.getEquippedStack(EquipmentSlot.CHEST), KEY) > 0 ? BOOST : 1;
    }
}
