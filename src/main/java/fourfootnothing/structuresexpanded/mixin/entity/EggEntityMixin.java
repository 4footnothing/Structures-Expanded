package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.advancement.ColourAdvancements;
import net.minecraft.entity.projectile.thrown.EggEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Feeling A Bit Blue: a blue egg hitting a player, checked before the hit drops their shoulder parrots.
@Mixin(EggEntity.class)
public abstract class EggEntityMixin {

    @Inject(method = "onEntityHit", at = @At("HEAD"))
    private void structuresexpanded$hit(EntityHitResult hit, CallbackInfo ci) {
        if (hit.getEntity() instanceof ServerPlayerEntity player && ((ThrownItemEntity) (Object) this).getStack().isOf(Items.BLUE_EGG)) {
            ColourAdvancements.blueEgg(player);
        }
    }
}
