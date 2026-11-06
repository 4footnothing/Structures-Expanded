package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

// Long Road Carrot (Taking The Long Road gives one): fed to a horse (any horse-like mount), it gets 2x max health (healed to full) and
// 5x speed for good (saved attribute modifiers, on top of a Boosted Carrot's). Once per horse.
public final class LongRoadCarrot {

    public static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("long_road_carrot"));
    public static final Item ITEM = new Item(new Item.Settings().registryKey(KEY).rarity(Rarity.EPIC));
    private static final Identifier BOOST = Structuresexpanded.id("long_road_carrot");
    private static final double HEALTH = 1, SPEED = 4; // x2, x5

    public static void register() {
        Registry.register(Registries.ITEM, KEY, ITEM);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(entries -> entries.addAfter(BoostedCarrot.ITEM, ITEM));
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!stack.isOf(ITEM) || !(entity instanceof AbstractHorseEntity horse)) {
                return ActionResult.PASS;
            }
            EntityAttributeInstance health = horse.getAttributeInstance(EntityAttributes.MAX_HEALTH), speed = horse.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
            if (health == null || speed == null || speed.hasModifier(BOOST)) {
                return ActionResult.PASS;
            }
            if (world instanceof ServerWorld serverWorld) {
                health.addPersistentModifier(new EntityAttributeModifier(BOOST, HEALTH, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                speed.addPersistentModifier(new EntityAttributeModifier(BOOST, SPEED, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                horse.setHealth(horse.getMaxHealth());
                stack.decrementUnlessCreative(1, player);
                serverWorld.playSound(null, horse.getBlockPos(), SoundEvents.ENTITY_HORSE_EAT, SoundCategory.NEUTRAL, 1.0F, 0.8F);
                serverWorld.spawnParticles(ParticleTypes.HEART, horse.getX(), horse.getBodyY(0.6), horse.getZ(), 8, 0.5, 0.5, 0.5, 0);
                serverWorld.spawnParticles(ParticleTypes.HAPPY_VILLAGER, horse.getX(), horse.getBodyY(0.6), horse.getZ(), 16, 0.6, 0.6, 0.6, 0);
            }
            return ActionResult.SUCCESS;
        });
    }
}
