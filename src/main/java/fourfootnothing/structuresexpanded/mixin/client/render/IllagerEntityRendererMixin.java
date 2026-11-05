package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.GlidingIllagerState;
import fourfootnothing.structuresexpanded.client.render.IllagerElytraFeature;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.IllagerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.IllagerEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.IllagerEntityRenderState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.IllagerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IllagerEntityRenderer.class)
public abstract class IllagerEntityRendererMixin<T extends IllagerEntity, S extends IllagerEntityRenderState> {

    // Illagers get vanilla's elytra layer (IllagerElytraFeature).
    @SuppressWarnings({"unchecked", "rawtypes"})
    @Inject(method = "<init>", at = @At("TAIL"))
    private void structuresexpanded$elytraLayer(EntityRendererFactory.Context ctx, IllagerEntityModel<S> model, float shadowRadius, CallbackInfo ci) {
        ((LivingEntityRendererInvoker) this).structuresexpanded$addFeature(new IllagerElytraFeature((FeatureRendererContext) this, ctx.getEntityModels(), ctx.getEquipmentRenderer()));
    }

    // An elytra in the chest slot: its stack, gliding and wing angles, the way BipedEntityRenderer fills them for players.
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/mob/IllagerEntity;Lnet/minecraft/client/render/entity/state/IllagerEntityRenderState;F)V", at = @At("TAIL"))
    private void structuresexpanded$wings(T illager, S state, float tickProgress, CallbackInfo ci) {
        ItemStack chest = illager.getEquippedStack(EquipmentSlot.CHEST);
        BipedEntityRenderState wings = null;
        if (chest.contains(DataComponentTypes.GLIDER)) {
            wings = new BipedEntityRenderState();
            wings.equippedChestStack = chest;
            wings.isGliding = illager.isGliding();
            wings.leftWingPitch = illager.elytraFlightController.leftWingPitch(tickProgress);
            wings.leftWingYaw = illager.elytraFlightController.leftWingYaw(tickProgress);
            wings.leftWingRoll = illager.elytraFlightController.leftWingRoll(tickProgress);
        }
        ((GlidingIllagerState) state).structuresexpanded$setWings(wings);
    }
}
