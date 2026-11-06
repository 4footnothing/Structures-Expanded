package fourfootnothing.structuresexpanded.item;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;
import net.minecraft.util.Unit;
import net.minecraft.util.math.MathHelper;

import java.util.List;

// Rocket Man's Elytra (Rocket Man gives one, loot_table/reward/rocket_man): an unbreakable elytra marked in its custom data. Gliding with it
// covers up to 10x the ground: each tick's glide is stretched by 1x at slow speeds rising to 10x from 1 block a tick (LivingEntityGlidingMixin),
// the physics (speed, rockets, wall damage) staying vanilla. Servers don't call that moving too quickly (ServerPlayNetworkHandlerMixin).
public final class RocketElytra {

    public static final String MARK = "structuresexpanded:rocket_man";
    private static final double MAX = 10, SLOW = 0.3, FULL = 1.0; // blocks a tick: no stretch below SLOW, the whole 10x from FULL

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.addAfter(Items.ELYTRA, create()));
    }

    // The same elytra the reward loot table makes (also for the creative tab and the Book of Utility).
    public static ItemStack create() {
        ItemStack stack = new ItemStack(Items.ELYTRA);
        NbtCompound mark = new NbtCompound();
        mark.putBoolean(MARK, true);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(mark));
        stack.set(DataComponentTypes.UNBREAKABLE, Unit.INSTANCE);
        stack.set(DataComponentTypes.ITEM_NAME, Text.literal("Rocket Man's Elytra"));
        stack.set(DataComponentTypes.RARITY, Rarity.EPIC);
        stack.set(DataComponentTypes.LORE, new LoreComponent(List.of(Text.literal("Flies up to 10x faster").formatted(Formatting.BLUE))));
        return stack;
    }

    public static boolean isOne(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return stack.isOf(Items.ELYTRA) && data != null && data.contains(MARK);
    }

    // Gliding on one (any slot that can glide).
    public static boolean flying(LivingEntity entity) {
        if (!entity.isGliding()) {
            return false;
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (isOne(entity.getEquippedStack(slot)) && LivingEntity.canGlideWith(entity.getEquippedStack(slot), slot)) {
                return true;
            }
        }
        return false;
    }

    // How far this tick's glide is stretched.
    public static double stretch(LivingEntity entity, double speed) {
        return flying(entity) ? 1 + (MAX - 1) * MathHelper.clamp((speed - SLOW) / (FULL - SLOW), 0, 1) : 1;
    }
}
