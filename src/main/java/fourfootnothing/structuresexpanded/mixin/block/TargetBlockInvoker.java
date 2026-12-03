package fourfootnothing.structuresexpanded.mixin.block;

import net.minecraft.block.BlockState;
import net.minecraft.block.TargetBlock;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// A thrown axe (not a projectile entity) lights a target block like an arrow: the power it gives, 15 = bullseye (ThrownAxes).
@Mixin(TargetBlock.class)
public interface TargetBlockInvoker {

    @Invoker("trigger")
    static int structuresexpanded$trigger(WorldAccess world, BlockState state, BlockHitResult hit, Entity entity) {
        throw new AssertionError();
    }
}
