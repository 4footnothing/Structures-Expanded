package fourfootnothing.structuresexpanded.mixin.item;

import fourfootnothing.structuresexpanded.boss.BossArenas;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BucketItem;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BucketItem.class)
public abstract class BucketItemMixin {

    // Like blocks (BlockItemMixin): no water or lava poured into a boss's structure where building isn't allowed (creative still can).
    @Inject(method = "placeFluid", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$noFluidsInArenas(LivingEntity user, World world, BlockPos pos, BlockHitResult hitResult, CallbackInfoReturnable<Boolean> cir) {
        if (user instanceof ServerPlayerEntity player && !player.isCreative() && BossArenas.blocksBuilding(world, pos)) {
            player.sendMessage(Text.literal("You can't pour that here while its boss is fighting").formatted(Formatting.RED), true);
            player.networkHandler.sendPacket(new BlockUpdateS2CPacket(world, pos)); // the client already showed the fluid there
            player.currentScreenHandler.syncState();
            cir.setReturnValue(false);
        }
    }
}
