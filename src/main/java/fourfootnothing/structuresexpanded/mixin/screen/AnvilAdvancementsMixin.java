package fourfootnothing.structuresexpanded.mixin.screen;

import fourfootnothing.structuresexpanded.advancement.AnvilAdvancements;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.screen.AnvilScreenHandler;
import net.minecraft.screen.Property;
import net.minecraft.screen.ScreenHandlerContext;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The Tinkerer branch: what a taken anvil job cost, what went in, and whether the anvil broke (AnvilAdvancements).
@Mixin(AnvilScreenHandler.class)
public class AnvilAdvancementsMixin {

    @Shadow
    @Final
    private Property levelCost;
    @Unique
    private int structuresexpanded$cost;
    @Unique
    private ItemStack structuresexpanded$left = ItemStack.EMPTY;
    @Unique
    private ItemStack structuresexpanded$right = ItemStack.EMPTY;
    @Unique
    private boolean structuresexpanded$anvil;

    @Inject(method = "onTakeOutput", at = @At("HEAD"))
    private void structuresexpanded$beforeTake(PlayerEntity player, ItemStack stack, CallbackInfo ci) {
        structuresexpanded$cost = levelCost.get();
        structuresexpanded$left = ((ForgingScreenHandlerAccessor) this).structuresexpanded$getInput().getStack(0).copy();
        structuresexpanded$right = ((ForgingScreenHandlerAccessor) this).structuresexpanded$getInput().getStack(1).copy();
        structuresexpanded$anvil = anvil();
    }

    @Inject(method = "onTakeOutput", at = @At("TAIL"))
    private void structuresexpanded$afterTake(PlayerEntity player, ItemStack stack, CallbackInfo ci) {
        if (player instanceof ServerPlayerEntity serverPlayer) {
            AnvilAdvancements.taken(serverPlayer, structuresexpanded$left, structuresexpanded$right, stack, structuresexpanded$cost, structuresexpanded$anvil && !anvil());
        }
        structuresexpanded$left = ItemStack.EMPTY;
        structuresexpanded$right = ItemStack.EMPTY;
    }

    @Unique
    private boolean anvil() {
        ScreenHandlerContext context = ((ForgingScreenHandlerAccessor) this).structuresexpanded$getContext();
        return context.get((world, pos) -> world.getBlockState(pos).isIn(BlockTags.ANVIL), false);
    }
}
