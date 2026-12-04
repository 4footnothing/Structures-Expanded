package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.item.ThrownAxe;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.minecraft.block.DecoratedPotBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.WeaponComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.passive.AllayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradedItem;
import net.minecraft.village.VillagerProfession;

import java.util.Optional;
import java.util.UUID;

// Axe Throw (axes, I only; level 30 enchanting table, master librarians): use (right click, not on a block that takes the axe) throws the
// main hand axe end over end (ThrownAxes). The axe stays in its slot inside a ThrownAxe stand-in (greyed, invisible in the hand, can't be
// dropped or moved) until it comes back; dying while it flies breaks it. Thrown again only after a full swing's cooldown.
public final class AxeThrow {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("axe_throw"));
    private static final int AWAY_TICKS = 20 * 60 * 10; // greyed until it's back (removed then)
    private static final int CHECK_INTERVAL = 20;

    private AxeThrow() {
    }

    public static void register() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (hand != Hand.MAIN_HAND || player.isSpectator() || !canThrow(player, stack)) {
                return ActionResult.PASS;
            }
            if (player instanceof ServerPlayerEntity server && world instanceof ServerWorld serverWorld) {
                throwAxe(server, serverWorld, stack);
            }
            return ActionResult.SUCCESS;
        });
        // Item frames, allays and decorated pots would take the stand-in out of the inventory.
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                ThrownAxe.isOne(player.getStackInHand(hand)) && (entity instanceof ItemFrameEntity || entity instanceof AllayEntity || entity instanceof ArmorStandEntity)
                        ? ActionResult.FAIL : ActionResult.PASS);
        UseBlockCallback.EVENT.register((player, world, hand, hit) ->
                ThrownAxe.isOne(player.getStackInHand(hand)) && world.getBlockState(hit.getBlockPos()).getBlock() instanceof DecoratedPotBlock ? ActionResult.FAIL : ActionResult.PASS);
        TradeOfferHelper.registerVillagerOffers(VillagerProfession.LIBRARIAN, 5, factories -> factories.add((entity, random) -> {
            var enchantment = entity.getWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(KEY);
            return enchantment.map(entry -> new TradeOffer(new TradedItem(Items.EMERALD, 24 + random.nextInt(17)), Optional.of(new TradedItem(Items.BOOK)),
                    EnchantmentHelper.getEnchantedBookWith(new EnchantmentLevelEntry(entry, 1)), 12, 30, 0.2F)).orElse(null);
        }));
        ServerTickEvents.END_WORLD_TICK.register(ThrownAxes::tick);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % CHECK_INTERVAL == 0) {
                server.getPlayerManager().getPlayerList().forEach(AxeThrow::restoreStale);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> ThrownAxes.returnAll(server)); // before the players are saved
    }

    public static boolean canThrow(PlayerEntity player, ItemStack stack) {
        return stack.isIn(ItemTags.AXES) && EnchantLevels.level(stack, KEY) > 0 && !player.getItemCooldownManager().isCoolingDown(stack);
    }

    private static void throwAxe(ServerPlayerEntity player, ServerWorld world, ItemStack stack) {
        UUID id = UUID.randomUUID();
        ItemStack axe = stack.copy();
        float damage = (float) player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE); // the axe is in the hand: a full swing's damage
        int cooldown = Math.max(1, Math.round(player.getAttackCooldownProgressPerTick())); // ticks to a full swing
        WeaponComponent weapon = axe.get(DataComponentTypes.WEAPON);
        ItemStack standIn = ThrownAxe.of(axe, id);
        player.setStackInHand(Hand.MAIN_HAND, standIn);
        player.getItemCooldownManager().set(standIn, AWAY_TICKS);
        ThrownAxes.launch(player, world, id, axe, damage, cooldown, weapon);
        world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_TRIDENT_THROW.value(), SoundCategory.PLAYERS, 1.0F, 0.8F);
        player.incrementStat(Stats.USED.getOrCreateStat(axe.getItem()));
        ProgressAdvancements.grant(player, "collection/axe_throwing", "thrown");
    }

    // The throw is over: its stand-in, wherever it is in the inventory, gives the axe back (EMPTY: it broke). False if it's gone (died).
    static boolean giveBack(ServerPlayerEntity player, UUID id, ItemStack axe, int cooldown) {
        player.getItemCooldownManager().remove(ThrownAxe.cooldownGroup(id));
        for (int slot = 0; slot < player.getInventory().size(); slot++) {
            if (id.equals(ThrownAxe.id(player.getInventory().getStack(slot)))) {
                player.getInventory().setStack(slot, axe);
                if (!axe.isEmpty()) {
                    player.getItemCooldownManager().set(axe, cooldown);
                }
                return true;
            }
        }
        return false;
    }

    // Every second: a stand-in whose throw isn't flying (logged out, server stopped or crashed mid-throw) gets its axe back.
    private static void restoreStale(ServerPlayerEntity player) {
        for (int slot = 0; slot < player.getInventory().size(); slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            UUID id = ThrownAxe.id(stack);
            if (ThrownAxe.isOne(stack) && (id == null || !ThrownAxes.isFlying(id))) {
                player.getInventory().setStack(slot, ThrownAxe.axe(stack));
            }
        }
        ItemStack cursor = player.currentScreenHandler.getCursorStack();
        if (ThrownAxe.isOne(cursor) && !ThrownAxes.isFlying(ThrownAxe.id(cursor))) {
            player.currentScreenHandler.setCursorStack(ThrownAxe.axe(cursor));
        }
    }

    // PlayerEntityMixin: dying (before the inventory drops, kept inventory too): every axe they had in the air breaks.
    public static void onDeath(ServerPlayerEntity player) {
        boolean broke = false;
        for (int slot = 0; slot < player.getInventory().size(); slot++) {
            if (ThrownAxe.isOne(player.getInventory().getStack(slot))) {
                player.getInventory().setStack(slot, ItemStack.EMPTY);
                broke = true;
            }
        }
        ThrownAxes.dropAll(player);
        if (broke) {
            player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_ITEM_BREAK.value(), SoundCategory.PLAYERS, 1.0F, 1.0F);
        }
    }
}
