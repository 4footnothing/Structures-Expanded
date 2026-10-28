package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.VillagerCompoundVillage;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerWorld.class)
public abstract class ServerWorldMixin {

    // "Is this a village?" (Bad Omen, raids, patrols, the Revenges): a villager compound is one too. The BlockPos-only overload calls this one.
    @Inject(method = "isNearOccupiedPointOfInterest(Lnet/minecraft/util/math/BlockPos;I)Z", at = @At("RETURN"), cancellable = true)
    private void structuresexpanded$compoundIsVillage(BlockPos pos, int maxDistance, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && VillagerCompoundVillage.contains((ServerWorld) (Object) this, pos)) {
            cir.setReturnValue(true);
        }
    }
}
