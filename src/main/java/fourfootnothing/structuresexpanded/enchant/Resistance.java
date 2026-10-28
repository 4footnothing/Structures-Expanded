package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// Resistance (any armour piece; data/structuresexpanded/enchantment/resistance.json): +25% knockback resistance per piece, all four = none.
// Bosses (Copperca, "boss" mobs, structure bosses) still knock the wearer back: their hits and arrows ignore it
// (LivingEntityMixin, MobEntityMixin, PersistentProjectileEntityMixin). Their scripted pushes set velocity and never used it.
public class Resistance {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("resistance"));
    private static final double PER_PIECE = 0.25;
    private static final List<EquipmentSlot> ARMOUR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static int bossKnockbacks; // > 0 while a boss's knockback is applied (server thread)

    public static boolean isBoss(@Nullable Entity entity) {
        return entity instanceof LivingEntity living && (CoppercaOrbitEvents.isCopperca(living) || StructureBosses.hasBossImmunities(living));
    }

    // Runs a knockback; a boss's knockback goes through Resistance.
    public static void knockback(@Nullable Entity knocker, Runnable knock) {
        if (!isBoss(knocker)) {
            knock.run();
            return;
        }
        bossKnockbacks++;
        try {
            knock.run();
        } finally {
            bossKnockbacks--;
        }
    }

    // Knockback resistance as takeKnockback sees it.
    public static double resistance(LivingEntity entity, double value) {
        return bossKnockbacks > 0 ? withoutResistance(entity, value) : value;
    }

    // Knockback resistance minus what Resistance adds.
    public static double withoutResistance(LivingEntity entity, double value) {
        long pieces = ARMOUR.stream().filter(slot -> entity.getEquippedStack(slot).getEnchantments().getEnchantments().stream()
                .anyMatch(enchantment -> enchantment.matchesKey(KEY))).count();
        return Math.max(0, value - pieces * PER_PIECE);
    }
}
