package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

// Strip Miner (pickaxes, I-II; data/structuresexpanded/enchantment/strip_miner.json): breaking a block also breaks the 4 behind it
// along the look vector's main axis; II also breaks the block under each of the 5 (a tunnel you can walk down). Extra blocks go through
// the player's own breaking, so Fortune / Silk Touch, durability, stats and protections all apply; unharvestable ones are skipped.
// Book: miner zombies 1% (loot_table/entities/cave_zombie_*), II from two I books on an anvil.
public class StripMiner {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("strip_miner"));
    private static final int LENGTH = 4;
    private static boolean breaking; // the extra blocks fire this event too

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!breaking && player instanceof ServerPlayerEntity serverPlayer && player.getMainHandStack().isSuitableFor(state)) {
                broke(serverPlayer, pos);
            }
        });
    }

    private static void broke(ServerPlayerEntity player, BlockPos pos) {
        ItemStack pickaxe = player.getMainHandStack();
        int level = EnchantLevels.level(pickaxe, KEY);
        if (level == 0) {
            return;
        }
        Direction facing = Direction.getFacing(player.getRotationVector()); // where they look
        List<BlockPos> targets = new ArrayList<>();
        for (int step = 0; step <= LENGTH; step++) {
            BlockPos at = pos.offset(facing, step);
            if (step > 0) {
                targets.add(at);
            }
            if (level >= 2 && facing.getAxis().isHorizontal()) {
                targets.add(at.down());
            }
        }
        breaking = true;
        try {
            for (BlockPos target : targets) {
                BlockState state = player.getWorld().getBlockState(target);
                if (player.getMainHandStack() != pickaxe || pickaxe.isEmpty()) {
                    break; // the pickaxe broke
                }
                if (state.getHardness(player.getWorld(), target) >= 0 && pickaxe.isSuitableFor(state)) {
                    player.interactionManager.tryBreakBlock(target);
                }
            }
        } finally {
            breaking = false;
        }
    }
}
