package fourfootnothing.structuresexpanded.mixin.screen;

import fourfootnothing.structuresexpanded.boss.StructureBossDrops;
import fourfootnothing.structuresexpanded.enchant.UnlockedLevels;
import fourfootnothing.structuresexpanded.item.QuietGlint;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.AnvilScreenHandler;
import net.minecraft.screen.Property;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Anvil keeps enchantments above the vanilla max (level V books), but two equal levels still can't combine past the max (IV + IV = IV).
// Levels that need an advancement (UnlockedLevels): no result while locked; Depth Strider III + III = IV once unlocked.
@Mixin(AnvilScreenHandler.class)
public class AnvilScreenHandlerMixin {

    @Shadow
    @Final
    private Property levelCost;

    @Unique
    private int structuresexpanded$leftLevel;  // level already on the item being enchanted
    @Unique
    private int structuresexpanded$rightLevel; // level on the book / second item
    @Unique
    private RegistryEntry<Enchantment> structuresexpanded$enchantment;
    @Unique
    private boolean structuresexpanded$locked;

    @Inject(method = "updateResult", at = @At("HEAD"))
    private void structuresexpanded$resetLocked(CallbackInfo ci) {
        structuresexpanded$locked = false;
    }

    @Redirect(method = "updateResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/component/type/ItemEnchantmentsComponent$Builder;getLevel(Lnet/minecraft/registry/entry/RegistryEntry;)I"))
    private int structuresexpanded$rememberLeft(ItemEnchantmentsComponent.Builder builder, RegistryEntry<Enchantment> enchantment) {
        structuresexpanded$enchantment = enchantment;
        return structuresexpanded$leftLevel = builder.getLevel(enchantment);
    }

    @Redirect(method = "updateResult", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/Object2IntMap$Entry;getIntValue()I"))
    private int structuresexpanded$rememberRight(Object2IntMap.Entry<?> entry) {
        return structuresexpanded$rightLevel = entry.getIntValue();
    }

    // Items that refuse Mending (Pigticus's Axe): no result if it would get it. Same for a locked level.
    @Inject(method = "updateResult", at = @At("TAIL"))
    private void structuresexpanded$noMending(CallbackInfo ci) {
        Slot output = ((ScreenHandler) (Object) this).getSlot(2);
        if (structuresexpanded$locked || StructureBossDrops.refusesMending(output.getStack())) {
            output.setStack(ItemStack.EMPTY);
            this.levelCost.set(0);
        }
        QuietGlint.enchanted(output.getStack(), ((ScreenHandler) (Object) this).getSlot(0).getStack().getEnchantments()); // unique gear enchanted here glints

    }

    // The cap becomes the higher of the vanilla max and the levels put in (so a V stays V, but combining never goes above what you had).
    @Redirect(method = "updateResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/enchantment/Enchantment;getMaxLevel()I"))
    private int structuresexpanded$allowHigherLevels(Enchantment enchantment) {
        PlayerEntity player = ((ForgingScreenHandlerAccessor) this).structuresexpanded$getPlayer();
        structuresexpanded$locked |= !UnlockedLevels.allowed(player, structuresexpanded$enchantment, structuresexpanded$leftLevel, structuresexpanded$rightLevel);
        int cap = Math.max(enchantment.getMaxLevel(), Math.max(structuresexpanded$leftLevel, structuresexpanded$rightLevel));
        return UnlockedLevels.cap(player, structuresexpanded$enchantment, structuresexpanded$leftLevel, structuresexpanded$rightLevel, cap);
    }
}
