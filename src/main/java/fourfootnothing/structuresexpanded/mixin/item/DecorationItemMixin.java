package fourfootnothing.structuresexpanded.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.advancement.CollectorAdvancements;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.item.DecorationItem;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A painting a player hangs counts its kind for Art Collection (CollectorAdvancements).
@Mixin(DecorationItem.class)
public abstract class DecorationItemMixin {

    @WrapOperation(method = "useOnBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntity(Lnet/minecraft/entity/Entity;)Z"))
    private boolean structuresexpanded$hung(World world, Entity entity, Operation<Boolean> original, ItemUsageContext context) {
        boolean spawned = original.call(world, entity);
        if (spawned && entity instanceof PaintingEntity painting && context.getPlayer() instanceof ServerPlayerEntity player) {
            CollectorAdvancements.hung(player, painting);
        }
        return spawned;
    }
}
