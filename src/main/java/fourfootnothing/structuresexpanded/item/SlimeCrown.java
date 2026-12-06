package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;

import java.util.List;

// The Slime King's crown: he and his guard wear one (head slot, drawn on slimes by client/render/SlimeCrownFeature), his drops add one
// (StructureBossDrops); players wear it on their heads (a 3D crown in the head slot, items/slime_crown.json).
public final class SlimeCrown {

    private static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("slime_crown"));
    public static final Item ITEM = new Item(new Item.Settings().registryKey(KEY).maxCount(1).rarity(Rarity.EPIC)
            .component(DataComponentTypes.EQUIPPABLE, EquippableComponent.builder(EquipmentSlot.HEAD).build())
            .component(DataComponentTypes.LORE, new LoreComponent(List.of(Text.literal("Worn by the Slime King and his guard.").styled(style -> style.withItalic(false).withColor(Formatting.DARK_PURPLE))))));
    private static final float RIDER_LIFT = 0.28F; // of the wearer's height: a rider sits on the crown's band, not hidden inside it

    private SlimeCrown() {
    }

    public static void register() {
        Registry.register(Registries.ITEM, KEY, ITEM);
    }

    // On the boss's head (never dropped: his drops give the crown).
    public static void wear(MobEntity mob) {
        if (!mob.getEquippedStack(EquipmentSlot.HEAD).isOf(ITEM)) {
            mob.equipStack(EquipmentSlot.HEAD, new ItemStack(ITEM));
            mob.setEquipmentDropChance(EquipmentSlot.HEAD, 0);
        }
    }

    // How far a rider is lifted (EntityMixin): both sides see the head slot.
    public static double riderLift(Entity vehicle, double height) {
        return vehicle instanceof SlimeEntity slime && slime.getEquippedStack(EquipmentSlot.HEAD).isOf(ITEM) ? height * RIDER_LIFT : 0;
    }
}
