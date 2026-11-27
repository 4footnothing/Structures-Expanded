package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.ElderGuardianEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import org.jetbrains.annotations.Nullable;

// Immunity (any armour piece, I; data/structuresexpanded/enchantment/immunity.json): harmful effects last 12.5% shorter per piece
// (all four = half). Infinite effects (the Copper Temple's Degradation), instant ones and an elder guardian's Mining Fatigue are untouched.
// Book: The Withered 10%, The Illusioner 33% (StructureBossDrops). Applied in LivingEntityMixin (addStatusEffect).
public class Immunity {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("immunity"));
    private static final float PER_PIECE = 0.125F;

    public static StatusEffectInstance shorten(LivingEntity entity, StatusEffectInstance effect, @Nullable Entity source) {
        StatusEffect type = effect.getEffectType().value();
        if (effect.isInfinite() || type.isInstant() || type.getCategory() != StatusEffectCategory.HARMFUL || source instanceof ElderGuardianEntity) {
            return effect;
        }
        int pieces = EnchantLevels.pieces(entity, KEY);
        return pieces == 0 ? effect : effect.withScaledDuration(1 - PER_PIECE * pieces);
    }
}
