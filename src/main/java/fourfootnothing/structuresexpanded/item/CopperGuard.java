package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

// Copper Guard armour: Copperca's chestplate, leggings and boots (loot_table/copperca) and the Copper Guard Helmet (a Copper Temple barrel,
// renamed from the template's "Copper Helmet" as it's placed: UniqueWeapons.swap). Copper-coloured names, no glint (QuietGlint). A player
// hit while wearing them gives the attacker 1 s of Degradation per piece worn.
public final class CopperGuard {

    private static final String KEY = "structuresexpanded:copper_guard"; // custom data marking a piece
    public static final int COLOR = 0xB87333;
    private static final int TICKS_PER_PIECE = 20;
    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private CopperGuard() {
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (!(entity instanceof PlayerEntity player) || !(source.getAttacker() instanceof LivingEntity attacker) || attacker == player || !attacker.isAlive()) {
                return;
            }
            long pieces = SLOTS.stream().filter(slot -> is(player.getEquippedStack(slot))).count();
            if (pieces > 0) {
                attacker.addStatusEffect(new StatusEffectInstance(ModEffects.DEGRADATION, (int) pieces * TICKS_PER_PIECE), player);
            }
        });
    }

    public static boolean is(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.contains(KEY);
    }

    // The template's Copper Helmet as a Copper Guard Helmet (its head and Thorns kept).
    public static ItemStack helmet(ItemStack old) {
        ItemStack stack = old.copy();
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Copper Guard Helmet").styled(style -> style.withItalic(false).withColor(COLOR)));
        stack.set(DataComponentTypes.LORE, new LoreComponent(List.of(lore("Worn by the cursed guards of the Copper Temple", Formatting.DARK_PURPLE), lore("Gives Degradation to whoever hits you.", Formatting.GOLD))));
        stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
        NbtCompound data = new NbtCompound();
        data.putBoolean(KEY, true);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        return stack;
    }

    // lore dark purple, special effects gold; not italic
    private static Text lore(String line, Formatting color) {
        return Text.literal(line).styled(style -> style.withItalic(false).withColor(color));
    }
}
