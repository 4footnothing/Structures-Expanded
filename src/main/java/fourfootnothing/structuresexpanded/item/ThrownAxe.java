package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.UseCooldownComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Stands in an Axe Throw axe's slot while the axe flies (AxeThrow): the axe itself is inside it (container), so it exists exactly once
// at all times. Looks like that axe in the inventory (its model, greyed by its own cooldown group), shows nothing in the hand
// (ItemModelManagerMixin), can't be dropped or moved (PlayerInventoryMixin, ScreenHandlerMixin); no attack damage, so it hits like a fist.
public final class ThrownAxe {

    public static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("thrown_axe"));
    public static final Item ITEM = new Item(new Item.Settings().registryKey(KEY).maxCount(1));
    private static final String THROW = "structuresexpanded_throw";

    private ThrownAxe() {
    }

    public static void register() {
        Registry.register(Registries.ITEM, KEY, ITEM);
    }

    public static boolean isOne(ItemStack stack) {
        return stack.isOf(ITEM);
    }

    // The stand-in for this axe on throw `id`.
    public static ItemStack of(ItemStack axe, UUID id) {
        ItemStack stack = new ItemStack(ITEM);
        stack.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(List.of(axe)));
        stack.set(DataComponentTypes.ITEM_MODEL, axe.getOrDefault(DataComponentTypes.ITEM_MODEL, Registries.ITEM.getId(axe.getItem())));
        stack.set(DataComponentTypes.USE_COOLDOWN, new UseCooldownComponent(1, Optional.of(cooldownGroup(id))));
        NbtCompound nbt = new NbtCompound();
        nbt.putString(THROW, id.toString());
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
        if (axe.hasGlint()) {
            stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        return stack;
    }

    // Its own cooldown group: greyed until that throw comes back, other thrown axes unaffected.
    public static Identifier cooldownGroup(UUID id) {
        return Structuresexpanded.id("thrown_axe/" + id);
    }

    @Nullable
    public static UUID id(ItemStack stack) {
        NbtComponent data = isOne(stack) ? stack.get(DataComponentTypes.CUSTOM_DATA) : null;
        try {
            return data == null ? null : data.copyNbt().getString(THROW).map(UUID::fromString).orElse(null);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // The axe inside (a copy), EMPTY if none.
    public static ItemStack axe(ItemStack stack) {
        return stack.getOrDefault(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT).copyFirstStack();
    }
}
