package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.server.command.EnchantCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// /enchant takes any level up to 255 (the most an item stores), not just the enchantment's max: Protection V, our level V books, Feather Falling VI.
// Ours are in the enchantment registry, so it lists them anyway; what an item takes and what clashes stay vanilla.
@Mixin(EnchantCommand.class)
public abstract class EnchantCommandMixin {

    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/enchantment/Enchantment;getMaxLevel()I"))
    private static int structuresexpanded$anyLevel(Enchantment enchantment, Operation<Integer> original) {
        return 255;
    }
}
