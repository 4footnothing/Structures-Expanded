package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fourfootnothing.structuresexpanded.backport.CamelHuskEntity;
import net.minecraft.entity.passive.CamelEntity;
import net.minecraft.sound.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// The camel husk's dash, dash-ready, sit and stand sounds (hard-coded camel sounds in 1.21.8).
@Mixin(CamelEntity.class)
public abstract class CamelEntityMixin {

    @ModifyExpressionValue(method = {"tick", "startJumping", "startSitting", "startStanding"}, at = {
            @At(value = "FIELD", target = "Lnet/minecraft/sound/SoundEvents;ENTITY_CAMEL_DASH_READY:Lnet/minecraft/sound/SoundEvent;"),
            @At(value = "FIELD", target = "Lnet/minecraft/sound/SoundEvents;ENTITY_CAMEL_DASH:Lnet/minecraft/sound/SoundEvent;"),
            @At(value = "FIELD", target = "Lnet/minecraft/sound/SoundEvents;ENTITY_CAMEL_SIT:Lnet/minecraft/sound/SoundEvent;"),
            @At(value = "FIELD", target = "Lnet/minecraft/sound/SoundEvents;ENTITY_CAMEL_STAND:Lnet/minecraft/sound/SoundEvent;")}, require = 4)
    private SoundEvent structuresexpanded$huskSound(SoundEvent sound) {
        return CamelHuskEntity.sound((CamelEntity) (Object) this, sound);
    }
}
