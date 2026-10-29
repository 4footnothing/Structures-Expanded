package fourfootnothing.structuresexpanded.mixin.block;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.advancement.UnopenedContainer;
import net.minecraft.block.entity.LockableContainerBlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LockableContainerBlockEntity.class)
public abstract class LockableContainerBlockEntityMixin implements UnopenedContainer {

    @Unique
    private static final String KEY = "structuresexpanded_unopened";

    @Unique
    private boolean structuresexpanded$unopened;

    @Override
    public void structuresexpanded$markUnopened() {
        structuresexpanded$unopened = true;
    }

    @Inject(method = "readData", at = @At("TAIL"))
    private void structuresexpanded$readUnopened(ReadView view, CallbackInfo ci) {
        structuresexpanded$unopened = view.getBoolean(KEY, false);
    }

    @Inject(method = "writeData", at = @At("TAIL"))
    private void structuresexpanded$writeUnopened(WriteView view, CallbackInfo ci) {
        if (structuresexpanded$unopened) {
            view.putBoolean(KEY, true);
        }
    }

    // Runs before the loot table is rolled: containers that still have one are counted by PlayerGeneratesContainerLootCriterionMixin instead.
    @Inject(method = "checkUnlocked", at = @At("RETURN"))
    private void structuresexpanded$countFirstOpening(PlayerEntity player, CallbackInfoReturnable<Boolean> cir) {
        if (!structuresexpanded$unopened || !cir.getReturnValueZ() || !(player instanceof ServerPlayerEntity serverPlayer) || player.isSpectator()) {
            return;
        }
        structuresexpanded$unopened = false;
        LockableContainerBlockEntity container = (LockableContainerBlockEntity) (Object) this;
        container.markDirty();
        if (!(container instanceof LootableContainerBlockEntity lootable) || lootable.getLootTable() == null) {
            ProgressAdvancements.chestLooted(serverPlayer);
        }
    }
}
