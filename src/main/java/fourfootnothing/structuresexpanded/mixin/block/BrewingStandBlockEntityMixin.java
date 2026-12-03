package fourfootnothing.structuresexpanded.mixin.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fourfootnothing.structuresexpanded.advancement.BrewingAdvancements;
import fourfootnothing.structuresexpanded.potion.LockedBrews;
import net.minecraft.block.entity.BrewingStandBlockEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.BrewingRecipeRegistry;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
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

    // Brewing advancements: what the ingredient turned the bottles into, for the last player who opened it.
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/entity/BrewingStandBlockEntity;craft(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/collection/DefaultedList;)V"))
    private static void structuresexpanded$brewed(World world, BlockPos pos, DefaultedList<ItemStack> slots, Operation<Void> original,
                                                  @Local(argsOnly = true) BrewingStandBlockEntity stand) {
        ItemStack ingredient = slots.get(3).copy();
        List<ItemStack> before = slots.subList(0, 3).stream().map(ItemStack::copy).toList();
        original.call(world, pos, slots);
        UUID brewer = ((BrewingStandBlockEntityMixin) (Object) stand).structuresexpanded$brewer;
        if (brewer != null && world.getServer() != null && world.getServer().getPlayerManager().getPlayer(brewer) instanceof ServerPlayerEntity player) {
            BrewingAdvancements.brewed(player, ingredient, before, slots.subList(0, 3));
        }
    }
}
