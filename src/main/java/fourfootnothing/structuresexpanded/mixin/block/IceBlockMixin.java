package fourfootnothing.structuresexpanded.mixin.block;

import fourfootnothing.structuresexpanded.boss.BossArenas;
import net.minecraft.block.BlockState;
import net.minecraft.block.IceBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IceBlock.class)
public class IceBlockMixin {

    // Ice in a boss arena (The Illusioner's and the Pupil's circles, their spikes) never melts: the ice spire's sea lanterns lit some to water.
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$noMeltingInArenas(BlockState state, ServerWorld world, BlockPos pos, Random random, CallbackInfo ci) {
        if (BossArenas.isProtected(world, pos)) {
            ci.cancel();
        }
    }
}
