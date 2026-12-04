package fourfootnothing.structuresexpanded.mixin.block;

import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageLock;
import net.minecraft.block.FireBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireBlock.class)
public abstract class FireBlockMixin {

    // Fire can't burn away a boss's structure while it lives, or a nether cage before its piglins die (breaking can't either).
    @Inject(method = "trySpreadingFire", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$noBurningArenas(World world, BlockPos pos, int spreadFactor, Random random, int currentAge, CallbackInfo ci) {
        if (!world.isClient() && (BossArenas.isProtected(world, pos) || NetherCageLock.isProtected(world, pos, 0))) {
            ci.cancel();
        }
    }
}
