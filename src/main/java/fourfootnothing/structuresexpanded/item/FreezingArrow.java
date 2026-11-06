package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.effect.Frozen;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.DispenserBlock;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ArrowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;

// Freezing Arrow (an arrow in a ring of 8 iceolite, recipe/freezing_arrow): flies and hits like an arrow, and freezes what it hits for
// half a second (Freeze: held in ice, half damage). Not bosses, not while Heated Up. In #minecraft:arrows, so bows and crossbows shoot it.
public final class FreezingArrow {

    private static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("freezing_arrow"));
    public static final Item ITEM = Registry.register(Registries.ITEM, KEY, new ArrowItem(new Item.Settings().registryKey(KEY)));
    private static final int FREEZE_TICKS = 10;

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> entries.addAfter(Items.SPECTRAL_ARROW, ITEM));
        DispenserBlock.registerProjectileBehavior(ITEM);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (blocked || !entity.isAlive() || !(source.getSource() instanceof PersistentProjectileEntity arrow) || !arrow.getItemStack().isOf(ITEM)
                    || entity.hasStatusEffect(ModEffects.FREEZE) || SnowPiercer.isBoss(entity)) {
                return;
            }
            if (entity instanceof ServerPlayerEntity player) {
                Frozen.freeze(player, FREEZE_TICKS);
            } else {
                entity.addStatusEffect(new StatusEffectInstance(ModEffects.FREEZE, FREEZE_TICKS));
            }
        });
    }
}
