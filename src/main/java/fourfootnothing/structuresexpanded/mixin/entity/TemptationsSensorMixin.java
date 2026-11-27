package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.backport.Backports;
import fourfootnothing.structuresexpanded.backport.CamelHuskEntity;
import net.minecraft.entity.ai.brain.sensor.TemptationsSensor;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Camel husks share the camel's brain: they follow rabbit feet, not cactus (each brain has its own sensor, so the field is per mob).
@Mixin(TemptationsSensor.class)
public abstract class TemptationsSensorMixin {

    @Unique
    private PathAwareEntity structuresexpanded$mob;

    @Inject(method = "sense(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/mob/PathAwareEntity;)V", at = @At("HEAD"))
    private void structuresexpanded$remember(ServerWorld world, PathAwareEntity mob, CallbackInfo ci) {
        structuresexpanded$mob = mob;
    }

    @ModifyReturnValue(method = "test(Lnet/minecraft/item/ItemStack;)Z", at = @At("RETURN"))
    private boolean structuresexpanded$camelHuskFood(boolean tempts, ItemStack stack) {
        return structuresexpanded$mob instanceof CamelHuskEntity ? stack.isIn(Backports.CAMEL_HUSK_FOOD) : tempts;
    }
}
