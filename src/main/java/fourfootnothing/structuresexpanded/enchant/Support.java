package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.List;

// Support (chestplates, I; data/structuresexpanded/enchantment/support.json): the wearer and every player within 10 blocks have the
// Support effect (SupportEffect), checked once a second. Each second it reaches another player counts toward Support Role.
// Book: Nature's Followers 0.1% (their loot tables).
public class Support {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("support"));
    private static final int INTERVAL = 20;
    private static final double RANGE_SQUARED = 10 * 10;
    private static final float DAMAGE_TAKEN = 0.9F;

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % INTERVAL == 0) {
                server.getWorlds().forEach(Support::pulse);
            }
        });
    }

    public static float damage(LivingEntity entity, float amount) {
        return entity.hasStatusEffect(ModEffects.SUPPORT) ? amount * DAMAGE_TAKEN : amount;
    }

    private static void pulse(ServerWorld world) {
        List<ServerPlayerEntity> wearers = world.getPlayers(player -> active(player) && EnchantLevels.level(player.getEquippedStack(EquipmentSlot.CHEST), KEY) > 0);
        for (ServerPlayerEntity player : world.getPlayers()) {
            boolean supported = false;
            for (ServerPlayerEntity wearer : wearers) {
                if (active(player) && wearer.squaredDistanceTo(player) <= RANGE_SQUARED) {
                    supported = true;
                    if (wearer != player) {
                        ProgressAdvancements.supported(wearer);
                    }
                }
            }
            StatusEffectInstance effect = player.getStatusEffect(ModEffects.SUPPORT);
            if (supported && effect == null) {
                player.addStatusEffect(new StatusEffectInstance(ModEffects.SUPPORT, StatusEffectInstance.INFINITE, 0, true, false, true));
            } else if (!supported && effect != null && effect.isInfinite()) { // a timed one came from /effect
                player.removeStatusEffect(ModEffects.SUPPORT);
            }
        }
    }

    private static boolean active(ServerPlayerEntity player) {
        return player.isAlive() && !player.isSpectator();
    }
}
