package fourfootnothing.structuresexpanded.effect;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

import java.util.Set;

// Degradation (copper temple): can't mine (same as the old block-break penalty) + armour degradation:
// every 3 seconds, 1 durability off every tool / shield / armour piece in the inventory (Unbreaking ignored).
public class DegradationEffect extends StatusEffect {

    private static final int INTERVAL = 60; // ticks between wear (3 seconds)
    // Wooden / stone tools and leather armour are left alone.
    private static final Set<Item> EXEMPT = Set.of(
            Items.WOODEN_SWORD, Items.WOODEN_PICKAXE, Items.WOODEN_AXE, Items.WOODEN_SHOVEL, Items.WOODEN_HOE,
            Items.STONE_SWORD, Items.STONE_PICKAXE, Items.STONE_AXE, Items.STONE_SHOVEL, Items.STONE_HOE,
            Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS);

    public DegradationEffect() {
        super(StatusEffectCategory.HARMFUL, 0x4E9A84); // oxidised copper green
        addAttributeModifier(EntityAttributes.BLOCK_BREAK_SPEED, Identifier.of("structuresexpanded", "effect.degradation"), -1.0, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    @Override
    public boolean canApplyUpdateEffect(int duration, int amplifier) {
        return true; // checked every tick, wears every INTERVAL (works with infinite duration)
    }

    @Override
    public boolean applyUpdateEffect(ServerWorld world, LivingEntity entity, int amplifier) {
        if (entity instanceof ServerPlayerEntity player && player.age % INTERVAL == 0 && !player.isCreative() && !player.isSpectator()) {
            wear(world, player);
        }
        return true;
    }

    private static void wear(ServerWorld world, ServerPlayerEntity player) {
        if (player.hasStatusEffect(ModEffects.COPPER_CURE)) {
            return; // Copper Cure protects all of it
        }
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.size(); slot++) { // main inventory, armour and offhand
            ItemStack stack = inventory.getStack(slot);
            if (!isAffected(stack)) {
                continue;
            }
            if (stack.getDamage() + 1 >= stack.getMaxDamage()) {
                world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 0.8F, 1.0F);
                stack.decrement(1);
            } else {
                stack.setDamage(stack.getDamage() + 1);
            }
        }
    }

    // Items Degradation wears down (and Copper Cure protects + gives the copper shimmer).
    public static boolean isAffected(ItemStack stack) {
        return !stack.isEmpty() && stack.isDamageable() && !EXEMPT.contains(stack.getItem()) && (isArmour(stack) || isToolOrShield(stack));
    }

    private static boolean isArmour(ItemStack stack) {
        return stack.isIn(ItemTags.HEAD_ARMOR) || stack.isIn(ItemTags.CHEST_ARMOR) || stack.isIn(ItemTags.LEG_ARMOR) || stack.isIn(ItemTags.FOOT_ARMOR);
    }

    private static boolean isToolOrShield(ItemStack stack) {
        return stack.isIn(ItemTags.PICKAXES) || stack.isIn(ItemTags.AXES) || stack.isIn(ItemTags.SHOVELS) || stack.isIn(ItemTags.SWORDS)
                || stack.isIn(ItemTags.HOES) || stack.isOf(Items.SHIELD);
    }
}
