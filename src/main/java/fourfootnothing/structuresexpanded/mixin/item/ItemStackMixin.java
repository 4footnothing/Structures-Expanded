package fourfootnothing.structuresexpanded.mixin.item;

import fourfootnothing.structuresexpanded.item.IceoliteUpgrade;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import org.apache.commons.lang3.function.TriConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiConsumer;

// An Iceolite Upgrade (IceoliteUpgrade): the piece's own armour toughness comes through 1 higher, worn and in the tooltip.
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    @ModifyVariable(method = "applyAttributeModifiers", at = @At("HEAD"), argsOnly = true)
    private BiConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier> structuresexpanded$iceoliteUpgrade(
            BiConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier> reader, EquipmentSlot slot) {
        return IceoliteUpgrade.wrap((ItemStack) (Object) this, slot, reader);
    }

    @Inject(method = "applyAttributeModifiers", at = @At("TAIL"))
    private void structuresexpanded$iceoliteUpgradeOwn(EquipmentSlot slot, BiConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier> reader, CallbackInfo ci) {
        IceoliteUpgrade.finish(reader);
    }

    @ModifyVariable(method = "applyAttributeModifier", at = @At("HEAD"), argsOnly = true)
    private TriConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier, AttributeModifiersComponent.Display> structuresexpanded$iceoliteUpgradeTooltip(
            TriConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier, AttributeModifiersComponent.Display> reader, AttributeModifierSlot slot) {
        return IceoliteUpgrade.wrap((ItemStack) (Object) this, slot, reader);
    }

    @Inject(method = "applyAttributeModifier", at = @At("TAIL"))
    private void structuresexpanded$iceoliteUpgradeTooltipOwn(AttributeModifierSlot slot,
                                                              TriConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier, AttributeModifiersComponent.Display> reader, CallbackInfo ci) {
        IceoliteUpgrade.finish(reader);
    }
}
