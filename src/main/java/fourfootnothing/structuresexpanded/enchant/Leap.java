package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;

// Leap (leggings, I-III; data/structuresexpanded/enchantment/leap.json): more jump strength, so its boost scales with the block's
// jump multiplier like a normal jump (honey halves it). Crafted (leap_book) or from the enchanting table (III needs a full one).
// Frog Legs: a jump with Leap III and Jump Boost II (the strongest a potion or beacon gives), from LivingEntityMixin.jump.
public class Leap {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("leap"));
    private static final int MAX = 3, JUMP_BOOST_TWO = 1; // amplifier

    public static void jumped(ServerPlayerEntity player) {
        StatusEffectInstance boost = player.getStatusEffect(StatusEffects.JUMP_BOOST);
        if (boost != null && boost.getAmplifier() >= JUMP_BOOST_TWO && EnchantLevels.level(player.getEquippedStack(EquipmentSlot.LEGS), KEY) >= MAX) {
            ProgressAdvancements.grant(player, "potion/frog_legs", "jump");
        }
    }
}
