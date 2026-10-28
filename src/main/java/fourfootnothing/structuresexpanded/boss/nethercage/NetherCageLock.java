package fourfootnothing.structuresexpanded.boss.nethercage;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

// While any of a nether cage's piglins is alive: its (trapped) chests won't open, survival players can't break the chests,
// the blocks under them or the piglins' perches, and explosions / endermen can't take any of its blocks (mixins).
public class NetherCageLock {

    private static final int MARGIN = 2; // extra blocks protected from explosions around the cage

    static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            BlockPos pos = hit.getBlockPos();
            if (world.isClient() || player.isCreative() || player.isSpectator()
                    || !(world.getBlockState(pos).getBlock() instanceof ChestBlock) || !NetherCageBosses.isLocked(world, pos, 0)) {
                return ActionResult.PASS;
            }
            player.sendMessage(Text.literal("Defeat all four piglins to open this chest").formatted(Formatting.RED), true);
            world.playSound(null, pos, SoundEvents.BLOCK_CHEST_LOCKED, SoundCategory.BLOCKS, 1F, 1F);
            return ActionResult.FAIL;
        });
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> player.isCreative() || !isGuarded(world, pos, state));
    }

    private static boolean isGuarded(World world, BlockPos pos, BlockState state) {
        return NetherCageBosses.isLocked(world, pos, 0) && (state.getBlock() instanceof ChestBlock
                || world.getBlockState(pos.up()).getBlock() instanceof ChestBlock || NetherCageBosses.isPerchFloor(world, pos));
    }

    // Explosions (and endermen, with extra reach) can't break it.
    public static boolean isProtected(World world, BlockPos pos, int extra) {
        return NetherCageBosses.isLocked(world, pos, MARGIN + extra);
    }
}
