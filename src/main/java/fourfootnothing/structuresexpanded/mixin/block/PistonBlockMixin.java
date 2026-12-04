package fourfootnothing.structuresexpanded.mixin.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.boss.ArenaPistons;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.PistonBlock;
import net.minecraft.block.piston.PistonHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PistonBlock.class)
public abstract class PistonBlockMixin {

    // A sticky piston's guarded pull (ArenaPistons) goes out as event 2 (retract, pull nothing), so clients don't pull it either.
    @WrapOperation(method = "tryMove", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/World;addSyncedBlockEvent(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;II)V"))
    private void structuresexpanded$guardedPull(World world, BlockPos pos, Block block, int type, int direction, Operation<Void> original) {
        if (type == 1 && block == Blocks.STICKY_PISTON) {
            PistonHandler pull = new PistonHandler(world, pos, Direction.byIndex(direction), false);
            if (!pull.calculatePush() && ArenaPistons.refuses(world, pos, pull, null)) {
                type = 2;
            }
        }
        original.call(world, pos, block, type, direction);
    }
}
