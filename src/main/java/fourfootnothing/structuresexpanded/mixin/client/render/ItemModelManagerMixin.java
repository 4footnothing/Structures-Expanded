package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.CopperGlint;
import fourfootnothing.structuresexpanded.client.render.CopperItemState;
import fourfootnothing.structuresexpanded.item.ThrownAxe;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// After an item's look is worked out: Copper Cure gear gets the copper glint, a Negotiator player's held items the emerald one.
@Mixin(ItemModelManager.class)
public class ItemModelManagerMixin {

    // A thrown axe's stand-in (ThrownAxe) shows in the inventory but not in a hand: the axe is in the air.
    @Inject(method = "update(Lnet/minecraft/client/render/item/ItemRenderState;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/world/World;Lnet/minecraft/entity/LivingEntity;I)V", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$hideThrownAxe(ItemRenderState state, ItemStack stack, ItemDisplayContext context, World world, LivingEntity entity, int seed, CallbackInfo ci) {
        if (ThrownAxe.isOne(stack) && (context.isFirstPerson() || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)) {
            ci.cancel();
        }
    }

    @Inject(method = "update(Lnet/minecraft/client/render/item/ItemRenderState;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/world/World;Lnet/minecraft/entity/LivingEntity;I)V", at = @At("RETURN"))
    private void structuresexpanded$copperGlint(ItemRenderState state, ItemStack stack, ItemDisplayContext context, World world, LivingEntity entity, int seed, CallbackInfo ci) {
        CopperGlint.Glint glint = CopperGlint.shouldShimmer(stack, context, entity);
        if (glint != null) {
            ((CopperItemState) state).structuresexpanded$applyCopperGlint(glint);
        }
    }
}
