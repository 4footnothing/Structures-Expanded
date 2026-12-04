package fourfootnothing.structuresexpanded.boss;

import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageLock;
import net.minecraft.block.piston.PistonHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

// While a boss lives, pistons move nothing in, out of or inside its structure (or a nether cage before its piglins die): such a push
// fails as if obsidian were in the way (PistonHandlerMixin) and a sticky piston retracts without pulling (PistonBlockMixin). After, they work again.
public class ArenaPistons {

    // After calculatePush filled the handler: the piston, its head's spot, a moved block, its destination or a crushed block is guarded.
    public static boolean refuses(World world, BlockPos piston, PistonHandler push, @Nullable BlockPos head) {
        if (world.isClient()) {
            return false; // clients don't know the arenas: the server decides, and sends no event for a refused push
        }
        if (guarded(world, piston) || (head != null && guarded(world, head))) {
            return true;
        }
        for (BlockPos pos : push.getMovedBlocks()) {
            if (guarded(world, pos) || guarded(world, pos.offset(push.getMotionDirection()))) {
                return true;
            }
        }
        for (BlockPos pos : push.getBrokenBlocks()) {
            if (guarded(world, pos)) {
                return true;
            }
        }
        return false;
    }

    private static boolean guarded(World world, BlockPos pos) {
        return BossArenas.isProtected(world, pos) || NetherCageLock.isProtected(world, pos, 0);
    }
}
