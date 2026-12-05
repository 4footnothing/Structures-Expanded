package fourfootnothing.structuresexpanded.item;

import net.minecraft.entity.LivingEntity;
import net.fabricmc.fabric.api.item.v1.EnchantmentEvents;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.enchantment.Enchantments;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.ElderGuardianEntity;
import net.minecraft.entity.mob.WardenEntity;
import fourfootnothing.structuresexpanded.effect.Frozen;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

// Snow Piercer (The Illusioner's bow, StructureBossDrops): whatever it hits (its arrows, or a swing with it) is frozen for 1s
// (Freeze: held in a block of ice, Frozen; any arrow's own effect too). Heated Up keeps it off; bosses are hit like by any bow.
// It comes with Curse of Vanishing and can't take Infinity.
public final class SnowPiercer {

    private static final String KEY = "structuresexpanded:snow_piercer"; // custom data marking the bow
    private static final int FREEZE_TICKS = 20;

    public static final String STACK = """
            {"id":"minecraft:bow","components":{"minecraft:custom_name":[{"text":"Snow Piercer","italic":false,"color":"aqua"}],\
            "minecraft:lore":[[{"text":"Freezes whatever it hits.","italic":false,"color":"gray"}]],"minecraft:rarity":"epic","minecraft:item_model":"structuresexpanded:snowpiercer_bow",\
            "minecraft:custom_data":{"structuresexpanded:snow_piercer":true},"minecraft:enchantment_glint_override":false,"minecraft:enchantments":{"minecraft:vanishing_curse":1}}}""";

    public static void register() {
        EnchantmentEvents.ALLOW_ENCHANTING.register((enchantment, target, context) ->
                isSnowPiercer(target) && enchantment.matchesKey(Enchantments.INFINITY) ? TriState.FALSE : TriState.DEFAULT); // it needs its arrows
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            ItemStack weapon = source.getWeaponStack();
            if (blocked || weapon == null || !isSnowPiercer(weapon) || !entity.isAlive() || entity.hasStatusEffect(ModEffects.FREEZE) || isBoss(entity)) {
                return;
            }
            if (entity instanceof ServerPlayerEntity player) {
                Frozen.freeze(player, FREEZE_TICKS);
            } else {
                entity.addStatusEffect(new StatusEffectInstance(ModEffects.FREEZE, FREEZE_TICKS));
            }
        });
    }

    // Bosses are hit like by any bow (ours can't take effects anyway; these are vanilla's).
    public static boolean isBoss(LivingEntity entity) {
        return StructureBosses.isStructureBoss(entity) || CoppercaOrbitEvents.isCopperca(entity) || entity instanceof WitherEntity
                || entity instanceof EnderDragonEntity || entity instanceof ElderGuardianEntity || entity instanceof WardenEntity;
    }

    public static boolean isSnowPiercer(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.contains(KEY);
    }
}
