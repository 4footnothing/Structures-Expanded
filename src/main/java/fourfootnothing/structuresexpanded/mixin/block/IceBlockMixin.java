package fourfootnothing.structuresexpanded.mixin.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import net.minecraft.block.BlockState;
import net.minecraft.block.IceBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IceBlock.class)
public class IceBlockMixin {

    // Ice in a boss arena (The Illusioner's and the Pupil's circles, their spikes) or anywhere in an ice spire never melts: the spire's
    // sea lanterns lit some to water, which ran out of it.
    @Inject(method = "melt", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$noMeltingInArenas(BlockState state, World world, BlockPos pos, CallbackInfo ci) {
        if (BossArenas.isProtected(world, pos) || IllusionerBoss.inSpire(world, pos)) {
            ci.cancel();
        }
    }

    // Broken ice in an ice spire leaves no water either.
    @WrapOperation(method = "afterBreak", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)Z"))
    private boolean structuresexpanded$noWaterInSpire(World world, BlockPos pos, BlockState state, Operation<Boolean> original) {
        return !IllusionerBoss.inSpire(world, pos) && original.call(world, pos, state);
    }
}
