package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.advancement.FishingAdvancements;
import net.minecraft.advancement.criterion.FishingRodHookedCriterion;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;

// Every rod reeled in (a catch or a hooked entity) goes past vanilla's fishing_rod_hooked trigger: junk and hooked mobs for FishingAdvancements.
@Mixin(FishingRodHookedCriterion.class)
public abstract class FishingRodHookedCriterionMixin {

    @Inject(method = "trigger", at = @At("HEAD"))
    private void structuresexpanded$reeled(ServerPlayerEntity player, ItemStack rod, FishingBobberEntity bobber, Collection<ItemStack> fishingLoots, CallbackInfo ci) {
        FishingAdvancements.reeled(player, bobber.getHookedEntity(), fishingLoots);
    }
}
