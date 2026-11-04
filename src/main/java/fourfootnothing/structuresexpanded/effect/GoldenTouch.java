package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.underground.MiningMobs;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

import java.util.Map;

// Golden Touch: while it lasts, the armour and tools in a player's inventory are swapped for their golden kind (golden stats and look)
// carrying everything the item had (enchantments, name, durability, custom data) plus ORIGINAL, the item it really is. Mining mobs' hits
// give 5 s (refreshed each hit); the Golden Touch potion 0:10 / 0:30 / 1:00, splash and tipped arrows a tenth (SplashPotionEntityMixin,
// ArrowEntityMixin). Golden items go back to normal when the effect ends, the moment they leave the player's own inventory (dropped,
// put in any other slot, inside a bundle) and before they're used on an entity or a block entity (armour stands, frames, pots).
public class GoldenTouch {

    public static final int HIT_TICKS = 100;
    public static final ComponentType<RegistryEntry<Item>> ORIGINAL = Registry.register(Registries.DATA_COMPONENT_TYPE, Structuresexpanded.id("golden_touch_original"),
            ComponentType.<RegistryEntry<Item>>builder().codec(Item.ENTRY_CODEC).packetCodec(Item.ENTRY_PACKET_CODEC).build());
    private static final Map<TagKey<Item>, Item> GOLDEN = Map.of(
            ItemTags.HEAD_ARMOR, Items.GOLDEN_HELMET, ItemTags.CHEST_ARMOR, Items.GOLDEN_CHESTPLATE, ItemTags.LEG_ARMOR, Items.GOLDEN_LEGGINGS,
            ItemTags.FOOT_ARMOR, Items.GOLDEN_BOOTS, ItemTags.PICKAXES, Items.GOLDEN_PICKAXE, ItemTags.AXES, Items.GOLDEN_AXE,
            ItemTags.SHOVELS, Items.GOLDEN_SHOVEL, ItemTags.HOES, Items.GOLDEN_HOE, ItemTags.SWORDS, Items.GOLDEN_SWORD);

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (!blocked && entity instanceof ServerPlayerEntity player && source.getAttacker() != null && source.getAttacker().getCommandTags().contains(MiningMobs.TAG)) {
                player.addStatusEffect(new StatusEffectInstance(ModEffects.GOLDEN_TOUCH, HIT_TICKS), source.getAttacker());
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerManager().getPlayerList().forEach(GoldenTouch::sweep));
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof ItemEntity item && isGolden(item.getStack())) {
                item.setStack(restore(item.getStack()));
            }
        });
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> restoreHand(player, hand));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> world.getBlockEntity(hit.getBlockPos()) != null ? restoreHand(player, hand) : ActionResult.PASS);
    }

    // Every tick: gild while the effect lasts, restore once it's gone; anything golden outside the player's own inventory is restored.
    private static void sweep(ServerPlayerEntity player) {
        boolean on = player.isAlive() && player.hasStatusEffect(ModEffects.GOLDEN_TOUCH);
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStack(slot);
            ItemStack now = on ? gild(stack) : restore(stack);
            if (now != stack) {
                inventory.setStack(slot, now);
            }
        }
        for (Slot slot : player.currentScreenHandler.slots) {
            if (slot.inventory != inventory && isGolden(slot.getStack())) {
                slot.setStack(restore(slot.getStack()));
            }
        }
        ItemStack cursor = player.currentScreenHandler.getCursorStack();
        if (!on && isGolden(cursor)) {
            player.currentScreenHandler.setCursorStack(restore(cursor));
        }
    }

    private static ActionResult restoreHand(PlayerEntity player, Hand hand) {
        if (!player.getWorld().isClient() && isGolden(player.getStackInHand(hand))) {
            player.setStackInHand(hand, restore(player.getStackInHand(hand)));
        }
        return ActionResult.PASS;
    }

    // Golden version of an armour piece or tool, or the same stack if it has none (or is golden already).
    static ItemStack gild(ItemStack stack) {
        if (stack.isEmpty() || stack.contains(ORIGINAL)) {
            return stack;
        }
        for (Map.Entry<TagKey<Item>, Item> golden : GOLDEN.entrySet()) {
            if (stack.isIn(golden.getKey()) && !stack.isOf(golden.getValue())) {
                ItemStack gilded = stack.copyComponentsToNewStack(golden.getValue(), stack.getCount());
                gilded.set(DataComponentTypes.MAX_DAMAGE, stack.get(DataComponentTypes.MAX_DAMAGE)); // its own durability
                gilded.set(DataComponentTypes.ITEM_NAME, stack.get(DataComponentTypes.ITEM_NAME)); // its own name
                gilded.set(ORIGINAL, stack.getRegistryEntry());
                return gilded;
            }
        }
        return stack;
    }

    // Back to the real item with everything it has now (damage taken while golden included); bundles restore what's inside.
    public static ItemStack restore(ItemStack stack) {
        RegistryEntry<Item> original = stack.get(ORIGINAL);
        if (original != null) {
            ItemStack back = stack.copyComponentsToNewStack(original.value(), stack.getCount()); // MAX_DAMAGE / ITEM_NAME come back as the original's own
            back.remove(ORIGINAL);
            return back;
        }
        BundleContentsComponent bundle = stack.get(DataComponentTypes.BUNDLE_CONTENTS);
        if (bundle != null && bundle.stream().anyMatch(GoldenTouch::isGolden)) {
            ItemStack back = stack.copy();
            back.set(DataComponentTypes.BUNDLE_CONTENTS, new BundleContentsComponent(bundle.stream().map(GoldenTouch::restore).toList()));
            return back;
        }
        return stack;
    }

    public static boolean isGolden(ItemStack stack) {
        return stack.contains(ORIGINAL) || (stack.contains(DataComponentTypes.BUNDLE_CONTENTS)
                && stack.get(DataComponentTypes.BUNDLE_CONTENTS).stream().anyMatch(GoldenTouch::isGolden));
    }

    // Splash potions and tipped arrows give a tenth of the drunk potion's time: scale = what to multiply their duration by.
    public static int thrownTicks(StatusEffectInstance effect, int ticks, float scale) {
        return effect.getEffectType() == ModEffects.GOLDEN_TOUCH ? Math.max(1, Math.round(ticks * scale)) : ticks;
    }

    public static StatusEffectInstance thrown(StatusEffectInstance effect, float scale) {
        int ticks = thrownTicks(effect, effect.getDuration(), scale);
        return ticks == effect.getDuration() ? effect : new StatusEffectInstance(effect.getEffectType(), ticks, effect.getAmplifier(), effect.isAmbient(),
                effect.shouldShowParticles(), effect.shouldShowIcon());
    }
}
