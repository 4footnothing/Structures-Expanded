package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import net.minecraft.advancement.criterion.EnchantedItemCriterion;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnchantedItemCriterion.class)
public abstract class EnchantedItemCriterionMixin {

    // Fired by the enchanting table only, with the levels the player paid (1-3): counts towards Sir Enchantalot / XP Throw Away.
    @Inject(method = "trigger", at = @At("HEAD"))
    private void structuresexpanded$countLevels(ServerPlayerEntity player, ItemStack stack, int levels, CallbackInfo ci) {
        ProgressAdvancements.enchanted(player, levels);
    }
}
