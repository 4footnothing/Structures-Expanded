package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageLock;
import net.minecraft.entity.mob.EndermanEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.entity.mob.EndermanEntity$PickUpBlockGoal")
public abstract class EndermanPickUpBlockGoalMixin {

    @Shadow
    @Final
    private EndermanEntity enderman;

    // Endermen can't pick up blocks in or next to a boss's structure while it lives (BossArenas), or a nether cage while a piglin lives.
    @Inject(method = "canStart", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$protectCopperTemple(CallbackInfoReturnable<Boolean> cir) {
        if (BossArenas.isNearProtected(this.enderman.getWorld(), this.enderman.getBlockPos(), 4)
                || NetherCageLock.isProtected(this.enderman.getWorld(), this.enderman.getBlockPos(), 4)) {
            cir.setReturnValue(false);
        }
    }
}
