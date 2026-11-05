package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.effect.Frozen;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

// Snow Piercer (The Illusioner's bow, StructureBossDrops): whatever it hits (its arrows, or a swing with it) is frozen for 5s
// (Freeze: players in a block of ice, Frozen; mobs can't walk or jump). Heated Up keeps it off; bosses can't be frozen.
public final class SnowPiercer {

    private static final String KEY = "structuresexpanded:snow_piercer"; // custom data marking the bow
    private static final int FREEZE_TICKS = 100;

    public static final String STACK = """
            {"id":"minecraft:bow","components":{"minecraft:custom_name":[{"text":"Snow Piercer","italic":false,"color":"aqua"}],\
            "minecraft:lore":[[{"text":"Freezes whatever it hits.","italic":false,"color":"gray"}]],"minecraft:rarity":"epic",\
            "minecraft:custom_data":{"structuresexpanded:snow_piercer":true}}}""";

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            ItemStack weapon = source.getWeaponStack();
            if (blocked || weapon == null || !isSnowPiercer(weapon) || !entity.isAlive() || entity.hasStatusEffect(ModEffects.FREEZE)) {
                return;
            }
            if (entity instanceof ServerPlayerEntity player) {
                Frozen.freeze(player, FREEZE_TICKS);
            } else {
                entity.addStatusEffect(new StatusEffectInstance(ModEffects.FREEZE, FREEZE_TICKS));
            }
        });
    }

    public static boolean isSnowPiercer(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.contains(KEY);
    }
}
