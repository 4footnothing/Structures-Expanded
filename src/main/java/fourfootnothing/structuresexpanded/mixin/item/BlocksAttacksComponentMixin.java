package fourfootnothing.structuresexpanded.mixin.item;

import fourfootnothing.structuresexpanded.shield.MobShields;
import net.minecraft.component.type.BlocksAttacksComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlocksAttacksComponent.class)
public abstract class BlocksAttacksComponentMixin {

    // A shield mob's disabled shield stays down as long as a player's would (MobShields; vanilla only keeps a player's item cooldown).
    @Inject(method = "applyShieldCooldown", at = @At("HEAD"))
    private void structuresexpanded$mobShieldDown(ServerWorld world, LivingEntity entity, float seconds, ItemStack stack, CallbackInfo ci) {
        MobShields.disabled(entity, Math.round(seconds * ((BlocksAttacksComponent) (Object) this).disableCooldownScale() * 20));
    }
}
