package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.enchant.Limitless;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;

// The Tinkerer branch (AnvilAdvancementsMixin, AnvilLimitlessMixin). Keep On Banging Away is a ProgressAdvancements goal on ANVIL_USES.
public final class AnvilAdvancements {

    private static final String WORKED = "structuresexpanded:anvil_uses"; // custom data: anvil jobs this item went through (unstackable items only)
    private static final int EXPENSIVE = 100, PRIZED = 100;

    private AnvilAdvancements() {
    }

    // The anvil just said Too Expensive (survival, no Limitless).
    public static void denied(PlayerEntity player) {
        if (player instanceof ServerPlayerEntity serverPlayer) {
            ProgressAdvancements.grant(serverPlayer, "tinkerer/denied", "denied");
        }
    }

    // left / right: the slots before the job; output: what the player took; broke: the anvil is gone.
    public static void taken(ServerPlayerEntity player, ItemStack left, ItemStack right, ItemStack output, int cost, boolean broke) {
        player.increaseStat(ProgressAdvancements.ANVIL_USES, 1);
        if (broke) {
            ProgressAdvancements.grant(player, "tinkerer/used_up", "broke");
        }
        if (!player.isInCreativeMode() && cost >= EXPENSIVE) {
            ProgressAdvancements.grant(player, "tinkerer/expensive_work", "paid");
        }
        if (Limitless.applying(left, right) && !left.isOf(Items.ENCHANTED_BOOK)) { // Limitless put on an item
            ProgressAdvancements.grant(player, "tinkerer/bypassed", "bypassed");
        }
        if (output.getMaxCount() == 1) { // a counter on this very item (another of its kind has its own); on stackable items it would stop them stacking
            int worked = output.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt().getInt(WORKED, 0) + 1;
            output.apply(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT, data -> data.apply(nbt -> nbt.putInt(WORKED, worked)));
            if (worked >= PRIZED) {
                ProgressAdvancements.grant(player, "tinkerer/prized_possession", "worked");
            }
        }
    }
}
