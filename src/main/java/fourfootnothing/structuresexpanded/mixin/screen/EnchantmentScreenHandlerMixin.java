package fourfootnothing.structuresexpanded.mixin.screen;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.enchant.LevelFiveBooks;
import fourfootnothing.structuresexpanded.item.QuietGlint;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.screen.EnchantmentScreenHandler;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(EnchantmentScreenHandler.class)
public abstract class EnchantmentScreenHandlerMixin {

    @Shadow
    @Final
    private Random random;
    @Shadow
    @Final
    private Inventory inventory;
    @Unique
    private ItemEnchantmentsComponent structuresexpanded$before;

    @Inject(method = "onButtonClick", at = @At("HEAD"))
    private void structuresexpanded$rememberEnchantments(PlayerEntity player, int id, CallbackInfoReturnable<Boolean> cir) {
        structuresexpanded$before = inventory.getStack(0).getEnchantments();
    }

    // Unique gear enchanted here gets its glint (QuietGlint).
    @Inject(method = "onButtonClick", at = @At("RETURN"))
    private void structuresexpanded$glint(PlayerEntity player, int id, CallbackInfoReturnable<Boolean> cir) {
        QuietGlint.enchanted(inventory.getStack(0), structuresexpanded$before);
    }

    // A level 30 slot now and then turns a Projectile Protection / Feather Falling IV into V (LevelFiveBooks.tableRoll).
    @ModifyReturnValue(method = "generateEnchantments", at = @At("RETURN"))
    private List<EnchantmentLevelEntry> structuresexpanded$rareFives(List<EnchantmentLevelEntry> entries, DynamicRegistryManager registries, ItemStack stack, int slot, int level) {
        return LevelFiveBooks.tableRoll(entries, level, random);
    }
}
