package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.advancement.AdvancementXp;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.PlayerAdvancementTracker;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Our advancements' levels (AdvancementXp), given with vanilla's rewards when one is finished.
@Mixin(PlayerAdvancementTracker.class)
public abstract class PlayerAdvancementTrackerMixin {

    @Shadow
    private ServerPlayerEntity owner;

    @Inject(method = "grantCriterion", at = @At(value = "INVOKE", target = "Lnet/minecraft/advancement/AdvancementRewards;apply(Lnet/minecraft/server/network/ServerPlayerEntity;)V"))
    private void structuresexpanded$levels(AdvancementEntry advancement, String criterion, CallbackInfoReturnable<Boolean> cir) {
        AdvancementXp.reward(owner, advancement);
    }
}
