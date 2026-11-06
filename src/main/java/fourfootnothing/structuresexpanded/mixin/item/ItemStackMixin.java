package fourfootnothing.structuresexpanded.mixin.item;

import fourfootnothing.structuresexpanded.item.IceoliteUpgrade;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import org.apache.commons.lang3.function.TriConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiConsumer;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    // An Iceolite Upgrade's +1 armour toughness, worn (equipment changes read it here).
    @Inject(method = "applyAttributeModifiers", at = @At("TAIL"))
    private void structuresexpanded$iceoliteUpgrade(EquipmentSlot slot, BiConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier> consumer, CallbackInfo ci) {
        IceoliteUpgrade.toughness((ItemStack) (Object) this, slot).ifPresent(modifier -> consumer.accept(EntityAttributes.ARMOR_TOUGHNESS, modifier));
    }

    // ... and in the tooltip, under the slot it's worn in.
    @Inject(method = "applyAttributeModifier", at = @At("TAIL"))
    private void structuresexpanded$iceoliteUpgradeTooltip(AttributeModifierSlot slot,
                                                           TriConsumer<RegistryEntry<EntityAttribute>, EntityAttributeModifier, AttributeModifiersComponent.Display> consumer, CallbackInfo ci) {
        ItemStack stack = (ItemStack) (Object) this;
        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable != null && AttributeModifierSlot.forEquipmentSlot(equippable.slot()) == slot) {
            IceoliteUpgrade.toughness(stack, equippable.slot()).ifPresent(modifier ->
                    consumer.accept(EntityAttributes.ARMOR_TOUGHNESS, modifier, AttributeModifiersComponent.Display.getDefault()));
        }
    }
}
