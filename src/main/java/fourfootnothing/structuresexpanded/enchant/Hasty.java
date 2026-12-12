package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

// Hasty (pickaxes, I-IV; data/structuresexpanded/enchantment/hasty.json): every 7,500 / 6,500 / 5,000 / 3,000 blocks that pickaxe
// mines, it gains a level of Efficiency. The count is kept on the pickaxe (custom data). Books: Miner, Drilling Machine, Excavator,
// Tunnel Borer (rewards), crafted Hasty I (Miner), higher levels on an anvil once unlocked (UnlockedLevels).
public class Hasty {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("hasty"));
    private static final int[] BLOCKS_PER_LEVEL = {0, 7_500, 6_500, 5_000, 3_000};
    private static final String MINED = "structuresexpanded_hasty_mined";

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerWorld serverWorld && state.getHardness(world, pos) > 0) { // instant breaks (torches, flowers) don't count
                mined(serverWorld, player, player.getMainHandStack());
            }
        });
    }

    private static void mined(ServerWorld world, PlayerEntity player, ItemStack pickaxe) {
        int level = Math.min(BLOCKS_PER_LEVEL.length - 1, EnchantLevels.level(pickaxe, KEY));
        if (level == 0 || !pickaxe.isIn(ItemTags.PICKAXES)) {
            return;
        }
        NbtComponent data = pickaxe.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT);
        int mined = data.copyNbt().getInt(MINED, 0) + 1;
        if (mined >= BLOCKS_PER_LEVEL[level]) {
            mined = 0;
            RegistryEntry<Enchantment> efficiency = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
            int next = EnchantLevels.level(pickaxe, Enchantments.EFFICIENCY) + 1;
            EnchantmentHelper.apply(pickaxe, builder -> builder.set(efficiency, next));
            player.sendMessage(Text.translatable("enchantment.structuresexpanded.hasty.level_up", Enchantment.getName(efficiency, next)).formatted(Formatting.GOLD), true);
            world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.6F, 1.4F);
        }
        int count = mined;
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, pickaxe, nbt -> nbt.putInt(MINED, count));
    }
}
