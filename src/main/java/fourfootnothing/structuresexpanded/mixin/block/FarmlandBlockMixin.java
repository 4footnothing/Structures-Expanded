package fourfootnothing.structuresexpanded.mixin.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.enchant.Fertiliser;
import net.minecraft.block.BlockState;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FarmlandBlock.class)
public abstract class FarmlandBlockMixin {

    // Fertiliser boots never trample farmland (or the crops on it) when landing on it.
    @WrapOperation(method = "onLandedUpon", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/FarmlandBlock;setToDirt(Lnet/minecraft/entity/Entity;Lnet/minecraft/block/BlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)V"))
    private void structuresexpanded$fertiliserNoTrample(Entity entity, BlockState state, World world, BlockPos pos, Operation<Void> original) {
        if (!Fertiliser.isWorn(entity)) {
            original.call(entity, state, world, pos);
        }
    }
}
