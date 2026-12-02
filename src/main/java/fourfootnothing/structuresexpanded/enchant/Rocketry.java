package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.Unit;
import org.jetbrains.annotations.Nullable;

// Rocketry (elytra, I-II; data/structuresexpanded/enchantment/rocketry.json): firework rockets boost a gliding wearer twice as hard, II
// twice that again (FireworkRocketEntityMixin, both sides). I: Mile High Club (reward), then crafted. II: Rocket Man gives an unbreakable
// elytra with it (loot_table/reward/rocket_man), and two I books combine into II on an anvil once you have it (UnlockedLevels).
public class Rocketry {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("rocketry"));
    private static final double[] BOOST = {1, 2, 4}; // by level

    public static double boost(@Nullable LivingEntity shooter) {
        return shooter != null && shooter.isGliding() ? BOOST[Math.min(EnchantLevels.level(shooter.getEquippedStack(EquipmentSlot.CHEST), KEY), BOOST.length - 1)] : 1;
    }

    // Rocket Man's reward, as the Book of Exploration shows it.
    public static ItemStack rocketManElytra(RegistryWrapper.WrapperLookup registries) {
        ItemStack elytra = new ItemStack(Items.ELYTRA);
        elytra.set(DataComponentTypes.UNBREAKABLE, Unit.INSTANCE);
        elytra.addEnchantment(registries.getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(KEY), 2);
        return elytra;
    }
}
