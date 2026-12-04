package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.stat.Stats;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Logger (axes, I-IV; data/structuresexpanded/enchantment/logger.json): breaking a tree's log also breaks the nearest 2 / 4 / 8 logs
// of trees around it (I-III, they needn't touch), or the whole tree (IV). A "tree" is a group of touching logs of one kind with natural
// (non-persistent) leaves on them, so houses and player-placed leaves never set it off. Each extra log costs 1 durability.
// Books: Logger I-IV advancements (rewards), crafted Logger I (Logger), higher levels on an anvil once unlocked (UnlockedLevels).
public class LoggerEnchant {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("logger"));
    private static final int[] EXTRA = {0, 2, 4, 8};
    private static final int AREA = 4;           // I-III: logs this far around the broken one (each axis)
    private static final int MAX_TREE = 512;     // logs looked at per tree
    private static final int WHOLE_TREE = 4;

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerWorld serverWorld && player instanceof ServerPlayerEntity serverPlayer && state.isIn(BlockTags.LOGS)) {
                broke(serverWorld, serverPlayer, pos, state.getBlock());
            }
        });
    }

    private static void broke(ServerWorld world, ServerPlayerEntity player, BlockPos pos, Block log) {
        ItemStack axe = player.getMainHandStack();
        int level = Math.min(WHOLE_TREE, EnchantLevels.level(axe, KEY));
        if (level == 0) {
            return;
        }
        Map<BlockPos, Boolean> isTree = new HashMap<>(); // log -> its group has natural leaves (filled per group)
        Set<BlockPos> tree = group(world, pos, log, isTree);
        if (!isTree.getOrDefault(pos, false)) {
            return;
        }
        List<BlockPos> targets = new ArrayList<>();
        if (level == WHOLE_TREE) {
            targets.addAll(tree);
        } else {
            for (BlockPos near : BlockPos.iterate(pos.add(-AREA, -AREA, -AREA), pos.add(AREA, AREA, AREA))) {
                if (!near.equals(pos) && world.getBlockState(near).isOf(log)
                        && (isTree.containsKey(near) ? isTree.get(near) : isTree(world, near.toImmutable(), log, isTree))) {
                    targets.add(near.toImmutable());
                }
            }
        }
        targets.remove(pos);
        targets.sort(Comparator.comparingDouble(target -> target.getSquaredDistance(pos)));
        int limit = level == WHOLE_TREE ? targets.size() : EXTRA[level];
        for (BlockPos target : targets.subList(0, Math.min(limit, targets.size()))) {
            if (!mayBreak(world, player, target)) {
                continue;
            }
            if (axe.isEmpty() || !world.breakBlock(target, true, player)) {
                break;
            }
            player.incrementStat(Stats.MINED.getOrCreateStat(log));
            axe.damage(1, player, EquipmentSlot.MAINHAND);
        }
    }

    // Only logs the player could break by hand: spawn protection, adventure mode, guarded boss structures and cages (their break events).
    private static boolean mayBreak(ServerWorld world, ServerPlayerEntity player, BlockPos pos) {
        return world.canEntityModifyAt(player, pos) && !player.isBlockBreakingRestricted(world, pos, player.interactionManager.getGameMode())
                && PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(world, player, pos, world.getBlockState(pos), world.getBlockEntity(pos));
    }

    private static boolean isTree(ServerWorld world, BlockPos start, Block log, Map<BlockPos, Boolean> isTree) {
        group(world, start, log, isTree);
        return isTree.get(start);
    }

    // The touching logs (corners too) of start's kind, start included even if it was just broken; records whether they're a tree.
    private static Set<BlockPos> group(ServerWorld world, BlockPos start, Block log, Map<BlockPos, Boolean> isTree) {
        Set<BlockPos> logs = new HashSet<>(List.of(start));
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(logs);
        boolean leaves = false;
        while (!queue.isEmpty() && logs.size() < MAX_TREE) {
            BlockPos at = queue.poll();
            for (Direction side : Direction.values()) {
                leaves |= isNaturalLeaves(world.getBlockState(at.offset(side)));
            }
            for (BlockPos next : BlockPos.iterate(at.add(-1, -1, -1), at.add(1, 1, 1))) {
                if (!logs.contains(next) && world.getBlockState(next).isOf(log)) {
                    BlockPos found = next.toImmutable();
                    logs.add(found);
                    queue.add(found);
                }
            }
        }
        for (BlockPos found : logs) {
            isTree.put(found, leaves);
        }
        return logs;
    }

    private static boolean isNaturalLeaves(BlockState state) {
        return state.isIn(BlockTags.LEAVES) && state.contains(LeavesBlock.PERSISTENT) && !state.get(LeavesBlock.PERSISTENT);
    }
}
