package fourfootnothing.structuresexpanded.mixin.screen;

import fourfootnothing.structuresexpanded.boss.StructureBossDrops;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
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
@Mixin(AnvilScreenHandler.class)
public class AnvilScreenHandlerMixin {

    @Shadow
    @Final
    private Property levelCost;

    @Unique
    private int structuresexpanded$leftLevel;  // level already on the item being enchanted
    @Unique
    private int structuresexpanded$rightLevel; // level on the book / second item

    @Redirect(method = "updateResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/component/type/ItemEnchantmentsComponent$Builder;getLevel(Lnet/minecraft/registry/entry/RegistryEntry;)I"))
    private int structuresexpanded$rememberLeft(ItemEnchantmentsComponent.Builder builder, RegistryEntry<Enchantment> enchantment) {
        return structuresexpanded$leftLevel = builder.getLevel(enchantment);
    }

    @Redirect(method = "updateResult", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/Object2IntMap$Entry;getIntValue()I"))
    private int structuresexpanded$rememberRight(Object2IntMap.Entry<?> entry) {
        return structuresexpanded$rightLevel = entry.getIntValue();
    }

    // Items that refuse Mending (Pigticus's Axe): no result if it would get it.
    @Inject(method = "updateResult", at = @At("TAIL"))
    private void structuresexpanded$noMending(CallbackInfo ci) {
        Slot output = ((ScreenHandler) (Object) this).getSlot(2);
        if (StructureBossDrops.refusesMending(output.getStack())) {
            output.setStack(ItemStack.EMPTY);
            this.levelCost.set(0);
        }
    }

    // The cap becomes the higher of the vanilla max and the levels put in (so a V stays V, but combining never goes above what you had).
    @Redirect(method = "updateResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/enchantment/Enchantment;getMaxLevel()I"))
    private int structuresexpanded$allowHigherLevels(Enchantment enchantment) {
        return Math.max(enchantment.getMaxLevel(), Math.max(structuresexpanded$leftLevel, structuresexpanded$rightLevel));
    }
}
