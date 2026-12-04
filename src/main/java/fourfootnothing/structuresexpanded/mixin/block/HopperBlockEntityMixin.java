package fourfootnothing.structuresexpanded.mixin.block;

import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterShip;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import net.minecraft.block.entity.Hopper;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HopperBlockEntity.class)
public abstract class HopperBlockEntityMixin {

    // Hoppers and hopper minecarts can't pull items out of a locked container on Lancaster's ship, in a boss's structure while it lives,
    // or in a nether cage until its four piglins are dead.
    @Inject(method = "extract(Lnet/minecraft/world/World;Lnet/minecraft/block/entity/Hopper;)Z", at = @At("HEAD"), cancellable = true)
    private static void structuresexpanded$lancasterLock(World world, Hopper hopper, CallbackInfoReturnable<Boolean> cir) {
        BlockPos above = BlockPos.ofFloored(hopper.getHopperX(), hopper.getHopperY() + 1, hopper.getHopperZ());
        if (LancasterShip.isLocked(world, above) || BossArenas.isProtected(world, above) || NetherCageBosses.isLocked(world, above, 0)) {
            cir.setReturnValue(false);
        }
    }
}
