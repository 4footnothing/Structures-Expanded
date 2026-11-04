package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.spawner.PhantomSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PhantomSpawner.class)
public abstract class PhantomSpawnerMixin {

    // Insomniac: phantoms skip the player like a spectator (their time since rest still counts).
    @WrapOperation(method = "spawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;isSpectator()Z"))
    private boolean structuresexpanded$insomniac(ServerPlayerEntity player, Operation<Boolean> original) {
        return original.call(player) || player.hasStatusEffect(ModEffects.INSOMNIAC);
    }
}
