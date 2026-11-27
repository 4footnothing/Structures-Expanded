package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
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

import java.util.function.Consumer;
import java.util.function.Predicate;

// Boosted Carrot: fed to a horse (any horse-like mount), it gets Speed II's +40% movement speed for good (a saved
// attribute modifier on top of its own speed). Once per horse, and not after a Long Road Carrot. Giddy Up gives one and unlocks its recipe.
public class BoostedCarrot {

    public static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("boosted_carrot"));
    public static final Item ITEM = new Item(new Item.Settings().registryKey(KEY).rarity(Rarity.RARE).food(LongRoadCarrot.NOTHING));
    public static final Identifier BOOST = Structuresexpanded.id("boosted_carrot");
    private static final double SPEED_TWO = 0.4; // Speed II: +20% per level

    public static void register() {
        Registry.register(Registries.ITEM, KEY, ITEM);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(entries -> entries.addAfter(Items.GOLDEN_CARROT, ITEM));
        feedOn(ITEM, horse -> !horse.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).hasModifier(BOOST)
                        && !horse.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).hasModifier(LongRoadCarrot.BOOST), // a Long Road horse is past it
                horse -> horse.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED)
                        .addPersistentModifier(new EntityAttributeModifier(BOOST, SPEED_TWO, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)));
    }

    // A carrot fed to a horse-like mount that takes it: boost it (server side), use one up, munch and sparkle. Also the Long Road Carrot.
    static void feedOn(Item item, Predicate<AbstractHorseEntity> takes, Consumer<AbstractHorseEntity> boost) {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!stack.isOf(item) || !(entity instanceof AbstractHorseEntity horse) || horse.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED) == null
                    || !takes.test(horse)) {
                return ActionResult.PASS;
            }
            if (world instanceof ServerWorld serverWorld) {
                boost.accept(horse);
                stack.decrementUnlessCreative(1, player);
                serverWorld.playSound(null, horse.getBlockPos(), SoundEvents.ENTITY_HORSE_EAT, SoundCategory.NEUTRAL, 1.0F, 1.0F);
                serverWorld.spawnParticles(ParticleTypes.HAPPY_VILLAGER, horse.getX(), horse.getBodyY(0.6), horse.getZ(), 12, 0.5, 0.5, 0.5, 0);
            }
            return ActionResult.SUCCESS;
        });
    }
}
