package fourfootnothing.structuresexpanded.mixin.screen;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.enchant.LevelFiveBooks;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.screen.EnchantmentScreenHandler;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(EnchantmentScreenHandler.class)
public abstract class EnchantmentScreenHandlerMixin {

    @Shadow
    @Final
    private Random random;

    // A level 30 slot now and then turns a Projectile Protection / Feather Falling IV into V (LevelFiveBooks.tableRoll).
    @ModifyReturnValue(method = "generateEnchantments", at = @At("RETURN"))
    private List<EnchantmentLevelEntry> structuresexpanded$rareFives(List<EnchantmentLevelEntry> entries, DynamicRegistryManager registries, ItemStack stack, int slot, int level) {
        return LevelFiveBooks.tableRoll(entries, level, random);
    }
}
