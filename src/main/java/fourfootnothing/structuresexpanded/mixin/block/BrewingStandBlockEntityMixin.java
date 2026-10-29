package fourfootnothing.structuresexpanded.mixin.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fourfootnothing.structuresexpanded.potion.LockedBrews;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BrewingStandBlockEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.BrewingRecipeRegistry;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingStandBlockEntityMixin {

    @Unique
    private UUID structuresexpanded$brewer; // last player who opened it (not saved: after a reload, open it again)

    @Inject(method = "createScreenHandler", at = @At("HEAD"))
    private void structuresexpanded$rememberBrewer(int syncId, PlayerInventory inventory, CallbackInfoReturnable<ScreenHandler> cir) {
        structuresexpanded$brewer = inventory.player.getUuid();
    }

    // Locked brews (LockedBrews) don't start for anyone else.
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/entity/BrewingStandBlockEntity;canCraft(Lnet/minecraft/recipe/BrewingRecipeRegistry;Lnet/minecraft/util/collection/DefaultedList;)Z"))
    private static boolean structuresexpanded$lockedBrews(BrewingRecipeRegistry registry, DefaultedList<ItemStack> slots, Operation<Boolean> original,
                                                          @Local(argsOnly = true) World world, @Local(argsOnly = true) BrewingStandBlockEntity stand) {
        if (!original.call(registry, slots)) {
            return false;
        }
        UUID brewer = ((BrewingStandBlockEntityMixin) (Object) stand).structuresexpanded$brewer;
        return LockedBrews.mayBrew(registry, slots, brewer == null || world.getServer() == null ? null : world.getServer().getPlayerManager().getPlayer(brewer));
    }
}
