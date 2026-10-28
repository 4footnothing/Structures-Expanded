package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import net.minecraft.advancement.criterion.PlayerGeneratesContainerLootCriterion;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerGeneratesContainerLootCriterion.class)
public abstract class PlayerGeneratesContainerLootCriterionMixin {

    // Fired the first time anyone opens a container with a loot table: counts towards Robber / Plundered.
    @Inject(method = "trigger", at = @At("HEAD"))
    private void structuresexpanded$countLooted(ServerPlayerEntity player, RegistryKey<LootTable> lootTable, CallbackInfo ci) {
        ProgressAdvancements.chestLooted(player);
    }
}
