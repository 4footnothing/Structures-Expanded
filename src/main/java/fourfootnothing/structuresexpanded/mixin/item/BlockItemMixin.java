package fourfootnothing.structuresexpanded.mixin.item;

import fourfootnothing.structuresexpanded.advancement.PumpkinAdvancements;
import fourfootnothing.structuresexpanded.boss.BossArenas;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public abstract class BlockItemMixin {

    // No building in a boss's structure while it lives (BossArenas: snow tower, illager camp; Copper Temple and illager airship only while
    // their boss is fighting; creative still can).
    @Inject(method = "place(Lnet/minecraft/item/ItemPlacementContext;)Lnet/minecraft/util/ActionResult;", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$noBuildingInArenas(ItemPlacementContext context, CallbackInfoReturnable<ActionResult> cir) {
        World world = context.getWorld();
        BlockPos pos = context.getBlockPos();
        if (context.getPlayer() instanceof ServerPlayerEntity player && !player.isCreative()
                && BossArenas.blocksBuilding(world, pos)) {
            player.sendMessage(Text.literal("You can't build here while its boss is fighting").formatted(Formatting.RED), true);
            player.currentScreenHandler.syncState(); // the client already took the block from its stack
            cir.setReturnValue(ActionResult.FAIL);
        }
    }

    // A carved pumpkin placed on Halloween (PumpkinAdvancements).
    @Inject(method = "place(Lnet/minecraft/item/ItemPlacementContext;)Lnet/minecraft/util/ActionResult;", at = @At("RETURN"))
    private void structuresexpanded$halloween(ItemPlacementContext context, CallbackInfoReturnable<ActionResult> cir) {
        if (cir.getReturnValue().isAccepted() && context.getPlayer() instanceof ServerPlayerEntity player) {
            PumpkinAdvancements.placed(player, ((BlockItem) (Object) this).getBlock());
        }
    }
}
