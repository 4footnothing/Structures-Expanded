package fourfootnothing.structuresexpanded.mixin.item;

import com.llamalad7.mixinextras.sugar.Local;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import net.minecraft.block.BlockState;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

// Bark Off: logs, wood, stems and bamboo blocks a player strips (not copper scraped or wax taken off) count into logs_stripped.
@Mixin(AxeItem.class)
public abstract class AxeItemMixin {

    @Inject(method = "useOnBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)Z"))
    private void structuresexpanded$countStripped(ItemUsageContext context, CallbackInfoReturnable<ActionResult> cir, @Local Optional<BlockState> stripped) {
        if (context.getPlayer() instanceof ServerPlayerEntity player && stripped.isPresent()
                && Registries.BLOCK.getId(stripped.get().getBlock()).getPath().startsWith("stripped_")) {
            ProgressAdvancements.stripped(player);
        }
    }
}
