package fourfootnothing.structuresexpanded.boss.lancaster;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import net.minecraft.item.ItemStack;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.effect.BadDealer;
import fourfootnothing.structuresexpanded.effect.Negotiator;
import fourfootnothing.structuresexpanded.locator.LocatorBooks;
import fourfootnothing.structuresexpanded.mixin.entity.MerchantEntityInvoker;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.WanderingTraderEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.MerchantScreenHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.TradedItem;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Lancaster (wandering trader, tag lancaster, on the large airship). Stats + bar: StructureBosses; loot: StructureBossDrops; projectiles hit his totem (EntityMixin).
// First load: fresh wandering trader trades, plus a Negotiator potion and two locator books (always Copper Temple) for sure.
// Every trade can be made DAILY_USES times a Minecraft day, then waits for the next day.
// Every 10% of his health a player takes calls a small, tough iron golem that hunts that player; whoever kills him gets Bad Dealer.
// His ship's containers open as people trade with him (LancasterShip).
public class LancasterBoss {

    public static final String TAG = "lancaster";
    private static final String STOCKED_TAG = "lancaster_stocked", ICEOLITE_TAG = "lancaster_iceolite";
    private static final String DAILY_TAG = "lancaster_daily";      // his trades were switched to DAILY_USES
    private static final String DAY_PREFIX = "lancaster_day:";      // + the day his trades last restocked
    private static final int DAILY_USES = 5;
    private static final String GOLEM_TAG = "lancaster_golem";
    private static final String TARGET_PREFIX = "lancaster_target:"; // + the hunted player's UUID, on the golem (survives a reload)
    private static final String COPPER_TEMPLE_BOOK = "copper_temple_locator";
    private static final int BOOK_PRICE = 16; // emeralds
    private static final int GOLEM_STEPS = 10; // one golem per this share of his max health
    private static final double GOLEM_HEALTH = 2, GOLEM_SCALE = 0.7, GOLEM_DAMAGE = 1.3; // x a normal iron golem
    private static final int HUNT_INTERVAL = 10;

    private static final Map<UUID, ServerWorld> GOLEMS = new HashMap<>(); // loaded golems

    public static boolean isLancaster(Entity entity) {
        return entity instanceof WanderingTraderEntity && entity.getCommandTags().contains(TAG);
    }

    public static void register() {
        LancasterShip.register();
        BossSaves.save(StructureBosses.LANCASTER, entity -> entity.getCommandTags().contains(GOLEM_TAG), lancaster -> {
        }); // all of his fight is on entities already (golems, tags, health): it only waits for its players
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof IronGolemEntity && entity.getCommandTags().contains(GOLEM_TAG)) {
                GOLEMS.put(entity.getUuid(), world);
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (isLancaster(entity) && entity.isAlive() && damage > 0 && source.getAttacker() instanceof ServerPlayerEntity player
                    && entity.getWorld() instanceof ServerWorld world) {
                for (int golem = healthSteps(entity, entity.getHealth() + damage) - healthSteps(entity, entity.getHealth()); golem > 0; golem--) {
                    callGolem((WanderingTraderEntity) entity, world, player);
                }
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!isLancaster(entity)) {
                return;
            }
            if (entity.getWorld() instanceof ServerWorld world) {
                LancasterShip.onDeath((WanderingTraderEntity) entity, world);
            }
            PlayerEntity killer = source.getAttacker() instanceof PlayerEntity player ? player : entity.getAttackingPlayer();
            if (killer != null) {
                BadDealer.curse(killer);
                killer.sendMessage(Text.literal("Lancaster's dying curse: no villager will trade with you.").formatted(Formatting.BLUE), false);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(LancasterBoss::tickGolems);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> GOLEMS.clear());
    }

    // How many 10% steps of health are left, rounded up. A hit crossing several calls that many golems; worked out from his health, so a
    // restart can't lose count or call one twice.
    private static int healthSteps(LivingEntity lancaster, double health) {
        return MathHelper.ceil(health * GOLEM_STEPS / lancaster.getMaxHealth());
    }

    // Every tick while he's loaded (StructureBosses).
    public static void tick(MobEntity lancaster, ServerWorld world) {
        if (!(lancaster instanceof WanderingTraderEntity trader)) {
            return;
        }
        if (trader.addCommandTag(STOCKED_TAG)) {
            stock(trader, world); // once: the tag stays on him
        }
        if (trader.addCommandTag(DAILY_TAG)) {
            trader.getOffers().replaceAll(offer -> new TradeOffer(offer.getFirstBuyItem(), offer.getSecondBuyItem(), offer.getSellItem(),
                    Math.min(offer.getUses(), DAILY_USES), DAILY_USES, offer.getMerchantExperience(), offer.getPriceMultiplier(), offer.getDemandBonus()));
        }
        if (trader.addCommandTag(ICEOLITE_TAG)) { // once (also for Lancasters stocked before it existed): 4 iceolite for an emerald
            trader.getOffers().add(new TradeOffer(new TradedItem(Items.EMERALD, 1), new ItemStack(ModBlocks.ICEOLITE, 4), DAILY_USES, 2, 0.05F));
        }
        if (world.getTime() % 20 == 0) {
            restockDaily(trader, world);
        }
        LancasterShip.tick(trader, world);
    }

    // After every trade with him (MerchantEntityMixin): counts towards his ship's containers.
    public static void onTrade(WanderingTraderEntity lancaster, ServerWorld world, TradeOffer offer) {
        LancasterShip.onTrade(lancaster, world);
        if (lancaster.getCustomer() instanceof ServerPlayerEntity player) {
            ProgressAdvancements.lancasterTrade(player);
        }
    }

    // A new Minecraft day (sleeping skips to one): every trade is back to DAILY_USES. The open trade screen is re-sent so it shows at once.
    private static void restockDaily(WanderingTraderEntity lancaster, ServerWorld world) {
        String today = DAY_PREFIX + world.getTimeOfDay() / 24000L;
        if (lancaster.getCommandTags().contains(today)) {
            return;
        }
        boolean first = !lancaster.getCommandTags().removeIf(tag -> tag.startsWith(DAY_PREFIX)); // no day yet: nothing to restock
        lancaster.addCommandTag(today);
        if (first) {
            return;
        }
        lancaster.getOffers().forEach(TradeOffer::resetUses);
        if (lancaster.getCustomer() instanceof ServerPlayerEntity player && player.currentScreenHandler instanceof MerchantScreenHandler screen) {
            player.sendTradeOffers(screen.syncId, lancaster.getOffers(), 1, lancaster.getExperience(), lancaster.isLeveledMerchant(), lancaster.canRefreshTrades());
        }
    }

    private static void stock(WanderingTraderEntity trader, ServerWorld world) {
        TradeOfferList offers = trader.getOffers();
        offers.clear(); // the template's trades are the same in every airship
        ((MerchantEntityInvoker) trader).structuresexpanded$fillRecipes();
        if (offers.stream().noneMatch(offer -> Negotiator.isPotion(offer.getSellItem()))) {
            offers.add(Negotiator.offer());
        }
        List<String> others = new ArrayList<>(LocatorBooks.ids());
        others.remove(COPPER_TEMPLE_BOOK);
        for (String book : List.of(COPPER_TEMPLE_BOOK, Util.getRandom(others, trader.getRandom()))) {
            LocatorBooks.stack(book)
                    .ifPresent(stack -> offers.add(new TradeOffer(new TradedItem(Items.EMERALD, BOOK_PRICE), stack, 1, 10, 0.05F)));
        }
    }

    // A small, tough iron golem steps out of him and goes after the player who hit him.
    private static void callGolem(WanderingTraderEntity lancaster, ServerWorld world, ServerPlayerEntity player) {
        IronGolemEntity golem = EntityType.IRON_GOLEM.create(world, SpawnReason.MOB_SUMMONED);
        if (golem == null) {
            return;
        }
        golem.refreshPositionAndAngles(lancaster.getX(), lancaster.getY(), lancaster.getZ(), lancaster.getYaw(), 0);
        multiply(golem, EntityAttributes.MAX_HEALTH, GOLEM_HEALTH);
        multiply(golem, EntityAttributes.SCALE, GOLEM_SCALE);
        multiply(golem, EntityAttributes.ATTACK_DAMAGE, GOLEM_DAMAGE);
        golem.setHealth(golem.getMaxHealth());
        golem.addCommandTag(GOLEM_TAG);
        golem.addCommandTag(TARGET_PREFIX + player.getUuidAsString());
        world.spawnEntity(golem);
        CoppercaDisplays.particle(world, ParticleTypes.CLOUD, golem.getX(), golem.getBodyY(0.5), golem.getZ(), 20, 0.5, 0.6, 0.5, 0.02);
        CoppercaDisplays.playSound(world, golem.getPos(), "minecraft:entity.iron_golem.repair", 1.0F, 0.8F);
        hunt(golem, world);
    }

    private static void multiply(IronGolemEntity golem, RegistryEntry<EntityAttribute> attribute, double multiplier) {
        EntityAttributeInstance instance = golem.getAttributeInstance(attribute);
        if (instance != null) {
            instance.setBaseValue(instance.getBaseValue() * multiplier);
        }
    }

    private static void tickGolems(MinecraftServer server) {
        if (server.getTicks() % HUNT_INTERVAL != 0) {
            return;
        }
        GOLEMS.entrySet().removeIf(entry -> {
            if (!(entry.getValue().getEntity(entry.getKey()) instanceof IronGolemEntity golem) || !golem.isAlive()) {
                return true; // died or unloaded (loading again re-adds it)
            }
            hunt(golem, entry.getValue());
            return false;
        });
    }

    // Keeps the golem angry at its player whenever they're around (angry at = vanilla's own target goal keeps chasing).
    private static void hunt(IronGolemEntity golem, ServerWorld world) {
        UUID id = huntedPlayer(golem);
        if (id != null && world.getPlayerByUuid(id) instanceof ServerPlayerEntity player && player.isAlive() && CoppercaDisplays.isFighter(player)) {
            golem.setAngryAt(id);
            golem.setAngerTime(HUNT_INTERVAL * 6);
            if (golem.getTarget() != player) {
                golem.setTarget(player);
            }
        }
    }

    @Nullable
    private static UUID huntedPlayer(IronGolemEntity golem) {
        for (String tag : golem.getCommandTags()) {
            if (tag.startsWith(TARGET_PREFIX)) {
                try {
                    return UUID.fromString(tag.substring(TARGET_PREFIX.length()));
                } catch (IllegalArgumentException e) {
                    return null;
                }
            }
        }
        return null;
    }
}
