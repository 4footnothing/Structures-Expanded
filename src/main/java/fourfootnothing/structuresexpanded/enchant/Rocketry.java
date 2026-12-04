package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import org.jetbrains.annotations.Nullable;

// Rocketry (elytra, I-II; data/structuresexpanded/enchantment/rocketry.json): firework rockets boost a gliding wearer twice as hard, II
// twice that again (FireworkRocketEntityMixin, both sides). I: Mile High Club (reward), then crafted. II: Rocket Man gives a II book
// (loot_table/reward/rocket_man), and two I books combine into II on an anvil once you have it (UnlockedLevels).
public class Rocketry {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("rocketry"));
    private static final double[] BOOST = {1, 2, 4}; // by level

    public static double boost(@Nullable LivingEntity shooter) {
        return shooter != null && shooter.isGliding() ? BOOST[Math.min(EnchantLevels.level(shooter.getEquippedStack(EquipmentSlot.CHEST), KEY), BOOST.length - 1)] : 1;
    }
}
