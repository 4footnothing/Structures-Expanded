package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.mob.PathAwareEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MeleeAttackGoal.class)
public abstract class MeleeAttackGoalMixin {

    @Shadow
    @Final
    protected PathAwareEntity mob;

    @Shadow
    private int cooldown;

    // Structure bosses with faster attacks wait less between swings (mobs have no attack speed attribute).
    @Inject(method = "resetCooldown", at = @At("TAIL"))
    private void structuresexpanded$bossAttackSpeed(CallbackInfo ci) {
        double speed = StructureBosses.attackSpeed(mob);
        if (speed != 1) {
            cooldown = Math.max(1, (int) Math.round(cooldown / speed));
        }
    }
}
