package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.world.VillagerCompoundVillage;
import net.minecraft.advancement.criterion.Criteria;
import net.minecraft.advancement.criterion.TickCriterion;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TickCriterion.class)
public abstract class TickCriterionMixin {

    // A vanilla raid won: its heroes standing at a villager compound get Fortress.
    @Inject(method = "trigger", at = @At("HEAD"))
    private void structuresexpanded$fortress(ServerPlayerEntity player, CallbackInfo ci) {
        if ((Object) this == Criteria.HERO_OF_THE_VILLAGE && VillagerCompoundVillage.contains(player.getWorld(), player.getBlockPos())) {
            VillagerCompoundVillage.defended(player);
        }
    }
}
