package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.AdvancementProgress;
import net.minecraft.block.Block;
import fourfootnothing.structuresexpanded.block.ModBlocks;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.advancement.criterion.CriterionProgress;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.stat.StatFormatter;
import net.minecraft.stat.StatHandler;
import net.minecraft.stat.Stats;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToLongFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

// Counting advancements: each has 10 "impossible" criteria (step_1..step_10) granted here as the count passes each tenth (checked
// every second), so the tab shows x/10 progress (AdvancementWidgetMixin shows the real count instead). The counts are statistics:
// our own (Statistics > General: blocks fertilised, trades with Lancaster, seconds frozen, chests looted, ender pearl distance, levels enchanted),
// sums kept in one of ours (logs picked up, blocks mined, distance on foot, distance riding mobs) or vanilla's (swim, elytra, boat).
// Distances are in cm and damage in tenths (vanilla's damage taken / blocked / dealt), so their goals count in units of 100 / 10. Explorer and Enchanter come with the first of their children; Miner needs every
// vanilla ore mined once (stone and deepslate kinds count as one). Late Nights / No Sleep Till Christmas: vanilla's time since rest.
public class ProgressAdvancements {

    public static final Identifier FERTILIZED = Structuresexpanded.id("blocks_fertilized");
    public static final Identifier LOGS = Structuresexpanded.id("logs_collected");
    public static final Identifier LANCASTER_TRADES = Structuresexpanded.id("lancaster_trades");
    public static final Identifier TIME_FROZEN = Structuresexpanded.id("time_frozen"); // seconds
    public static final Identifier BLOCKS_MINED = Structuresexpanded.id("blocks_mined");
    public static final Identifier CHESTS_LOOTED = Structuresexpanded.id("chests_looted");
    public static final Identifier PEARL_DISTANCE = Structuresexpanded.id("pearl_one_cm");
    public static final Identifier ON_FOOT = Structuresexpanded.id("on_foot_one_cm");
    public static final Identifier RIDING = Structuresexpanded.id("ride_mob_one_cm");
    public static final Identifier SUPPORT_TIME = Structuresexpanded.id("support_time"); // seconds, per player reached
    public static final Identifier MINING_MOBS = Structuresexpanded.id("mining_mobs_killed");
    public static final Identifier GOLDEN_TOUCH_TIME = Structuresexpanded.id("golden_touch_time"); // seconds
    public static final Identifier WATER_FROZEN = Structuresexpanded.id("water_frozen"); // blocks, by Ice Walker
    public static final Identifier LEVELS_ENCHANTED = Structuresexpanded.id("levels_enchanted"); // levels paid at the enchanting table
    public static final Identifier MOST_KILLED = Structuresexpanded.id("most_killed"); // kills of the mob type killed most
    public static final Identifier POPPIES_PLACED = Structuresexpanded.id("poppies_placed"); // vanilla's "used" count of poppies
    public static final Identifier PUMPKINS_CARVED = Structuresexpanded.id("pumpkins_carved"); // PumpkinBlockMixin
    public static final Identifier JUNK_FISHED = Structuresexpanded.id("junk_fished"); // FishingRodHookedCriterionMixin
    public static final Identifier SHIELD_POISON = Structuresexpanded.id("shield_poison_damage"); // tenths, like vanilla's damage stats (ShieldEnchants)
    public static final Identifier LOGS_STRIPPED = Structuresexpanded.id("logs_stripped"); // AxeItemMixin
    public static final Identifier ITEMS_CRAFTED = Structuresexpanded.id("items_crafted"); // vanilla's crafted counts, every item
    public static final Identifier ANVIL_USES = Structuresexpanded.id("anvil_uses"); // anvil jobs taken (AnvilAdvancements)
    private static final int TENTHS = 10;
    private static final int STEPS = 10, INTERVAL = 20, CM = 100;
    private static final int DAY = 24_000, LATE_NIGHTS = 10 * DAY, NO_SLEEP_TILL_CHRISTMAS = 364 * DAY; // ticks since a bed (or death)

    // unit: stat points per counted thing (100 cm per block). The tab shows stat / unit out of total (AdvancementWidgetMixin).
    public record Goal(String advancement, Identifier stat, long total, int unit) {
        Goal(String advancement, Identifier stat, long total) {
            this(advancement, stat, total, 1);
        }
    }

    private static final List<Goal> ALL = List.of(
            new Goal("outpost/fertilizing_business", FERTILIZED, 1_000),
            new Goal("collection/logging_co", LOGS, 10_000), new Goal("collection/deforestation", LOGS, 25_000),
            new Goal("collection/no_more_trees", LOGS, 50_000), new Goal("collection/poppy_plague", POPPIES_PLACED, 1_000),
            new Goal("trade/lancasters_trader", LANCASTER_TRADES, 25), new Goal("trade/lancasters_partner", LANCASTER_TRADES, 75),
            new Goal("potion/freeze_dont_move", TIME_FROZEN, 60), new Goal("potion/support_role", SUPPORT_TIME, 600),
            new Goal("potion/a_hint_of_gold", GOLDEN_TOUCH_TIME, 100), new Goal("potion/water_to_ice", WATER_FROZEN, 1_000),
            new Goal("mining/drilling_machine", BLOCKS_MINED, 25_000), new Goal("mining/excavator", BLOCKS_MINED, 50_000),
            new Goal("mining/tunnel_borer", BLOCKS_MINED, 100_000),
            new Goal("other/robber", CHESTS_LOOTED, 100), new Goal("other/plundered", CHESTS_LOOTED, 1_000),
            new Goal("other/breaking_up_the_mining_union", MINING_MOBS, 100), new Goal("combat/servant", Stats.MOB_KILLS, 10), new Goal("combat/targeted_attacks", MOST_KILLED, 100),
            new Goal("explorer/olympic_swimmer", Stats.SWIM_ONE_CM, 10_000, CM), new Goal("explorer/ultra_marathon", ON_FOOT, 30_000, CM),
            new Goal("explorer/mile_high_club", Stats.AVIATE_ONE_CM, 100_000, CM), new Goal("explorer/row_row_row_your_boat", Stats.BOAT_ONE_CM, 20_000, CM),
            new Goal("explorer/giddy_up", RIDING, 50_000, CM), new Goal("explorer/teleporter", PEARL_DISTANCE, 5_000, CM),
            new Goal("explorer/i_could_walk_500_miles", ON_FOOT, 804_672, CM), new Goal("explorer/going_in_for_a_quick_dip", Stats.SWIM_ONE_CM, 100_000, CM),
            new Goal("explorer/rocket_man", Stats.AVIATE_ONE_CM, 5_000_000, CM), new Goal("explorer/portal_gun", PEARL_DISTANCE, 300_000, CM),
            new Goal("explorer/taking_the_long_road", RIDING, 1_000_000, CM), new Goal("explorer/rowing_across_the_channel", Stats.BOAT_ONE_CM, 240_000, CM),
            new Goal("enchanter/sir_enchantalot", LEVELS_ENCHANTED, 300), new Goal("enchanter/xp_throw_away", LEVELS_ENCHANTED, 1_000),
            new Goal("combat/prone_to_injury", Stats.DAMAGE_TAKEN, 10_000, TENTHS), new Goal("combat/safety_measures", Stats.DAMAGE_BLOCKED_BY_SHIELD, 5_000, TENTHS),
            new Goal("combat/brawler", Stats.DAMAGE_DEALT, 20_000, TENTHS), new Goal("combat/am_i_a_pufferfish", SHIELD_POISON, 500, TENTHS),
            new Goal("collection/halloween_prep", PUMPKINS_CARVED, 1_000), new Goal("fishing/plenty_of_fish_in_the_sea", Stats.FISH_CAUGHT, 100),
            new Goal("fishing/buy_a_net", Stats.FISH_CAUGHT, 1_000), new Goal("fishing/ocean_cleanup", JUNK_FISHED, 100),
            new Goal("collection/bark_off", LOGS_STRIPPED, 100), new Goal("other/half_the_name_of_the_game", ITEMS_CRAFTED, 10_000),
            new Goal("enchanter/losing_lapis", Stats.ENCHANT_ITEM, 100), new Goal("tinkerer/keep_on_banging_away", ANVIL_USES, 100));
    private static final Map<Identifier, Goal> GOALS = ALL.stream().collect(Collectors.toMap(goal -> Structuresexpanded.id(goal.advancement()), goal -> goal));
    private static final String EXPLORER = "explorer/explorer", ENCHANTER = "enchanter/enchanter";
    private static final List<String> ENCHANTER_CHILDREN = List.of("enchanter/enchanted_kit", "enchanter/sir_enchantalot", "enchanter/rare_perk", "enchanter/losing_lapis");

    // Our stats that are sums of others, worked out again every second.
    private static final Map<Identifier, ToLongFunction<StatHandler>> SUMS = Map.of(
            ITEMS_CRAFTED, stats -> sum(Registries.ITEM.stream(), item -> stats.getStat(Stats.CRAFTED, item)),
            POPPIES_PLACED, stats -> stats.getStat(Stats.USED, Items.POPPY),
            MOST_KILLED, stats -> Registries.ENTITY_TYPE.stream().mapToLong(type -> stats.getStat(Stats.KILLED, type)).max().orElse(0),
            LOGS, stats -> sum(StreamSupport.stream(Registries.ITEM.iterateEntries(ItemTags.LOGS).spliterator(), false).map(RegistryEntry::value),
                    item -> stats.getStat(Stats.PICKED_UP, item)),
            BLOCKS_MINED, stats -> sum(Registries.BLOCK.stream(), block -> stats.getStat(Stats.MINED, block)),
            ON_FOOT, stats -> stats.getStat(Stats.CUSTOM, Stats.WALK_ONE_CM) + stats.getStat(Stats.CUSTOM, Stats.SPRINT_ONE_CM) + stats.getStat(Stats.CUSTOM, Stats.CROUCH_ONE_CM),
            RIDING, stats -> stats.getStat(Stats.CUSTOM, Stats.HORSE_ONE_CM) + stats.getStat(Stats.CUSTOM, Stats.PIG_ONE_CM)
                    + stats.getStat(Stats.CUSTOM, Stats.STRIDER_ONE_CM) + stats.getStat(Stats.CUSTOM, Stats.HAPPY_GHAST_ONE_CM));

    // Miner's criteria: each ore with all its kinds.
    private static final Map<String, List<Block>> ORES = Map.ofEntries(
            Map.entry("coal", List.of(Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE)), Map.entry("iron", List.of(Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE)),
            Map.entry("copper", List.of(Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE)), Map.entry("gold", List.of(Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE)),
            Map.entry("redstone", List.of(Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE)), Map.entry("lapis", List.of(Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE)),
            Map.entry("diamond", List.of(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE)), Map.entry("emerald", List.of(Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE)),
            Map.entry("nether_gold", List.of(Blocks.NETHER_GOLD_ORE)), Map.entry("quartz", List.of(Blocks.NETHER_QUARTZ_ORE)),
            Map.entry("ancient_debris", List.of(Blocks.ANCIENT_DEBRIS)), Map.entry("iceolite", List.of(ModBlocks.ICEOLITE_ORE)), Map.entry("cerami", List.of(ModBlocks.CERAMI_ORE)),
            Map.entry("iridium", List.of(ModBlocks.IRIDIUM_ORE, ModBlocks.DEEPSLATE_IRIDIUM_ORE)));

    @Nullable
    public static Goal goal(Identifier advancement) {
        return GOALS.get(advancement);
    }

    // Counts shown in the tab: exact below 10,000, then short (12.5K, 523K, 2.5M) so the title box stays narrow.
    public static String shortCount(long count) {
        if (count < 10_000) {
            return String.format("%,d", count);
        }
        String text = count < 1_000_000 ? String.format("%.1fK", count / 1_000.0) : String.format("%.1fM", count / 1_000_000.0);
        return text.replace(".0K", "K").replace(".0M", "M");
    }

    public static void register() {
        for (Identifier stat : List.of(FERTILIZED, LOGS, LANCASTER_TRADES, TIME_FROZEN, BLOCKS_MINED, CHESTS_LOOTED, SUPPORT_TIME, MINING_MOBS, GOLDEN_TOUCH_TIME, WATER_FROZEN, LEVELS_ENCHANTED, POPPIES_PLACED, MOST_KILLED,
                PUMPKINS_CARVED, JUNK_FISHED, LOGS_STRIPPED, ITEMS_CRAFTED, ANVIL_USES)) {
            Registry.register(Registries.CUSTOM_STAT, stat, stat);
            Stats.CUSTOM.getOrCreateStat(stat, StatFormatter.DEFAULT);
        }
        Registry.register(Registries.CUSTOM_STAT, SHIELD_POISON, SHIELD_POISON);
        Stats.CUSTOM.getOrCreateStat(SHIELD_POISON, StatFormatter.DIVIDE_BY_TEN);
        for (Identifier stat : List.of(PEARL_DISTANCE, ON_FOOT, RIDING)) {
            Registry.register(Registries.CUSTOM_STAT, stat, stat);
            Stats.CUSTOM.getOrCreateStat(stat, StatFormatter.DISTANCE);
        }
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % INTERVAL == 0) {
                server.getPlayerManager().getPlayerList().forEach(ProgressAdvancements::tick);
            }
        });
    }

    public static void fertilized(ServerPlayerEntity player, int blocks) {
        player.increaseStat(FERTILIZED, blocks);
    }

    // A trade with Lancaster (LancasterBoss).
    public static void lancasterTrade(ServerPlayerEntity player) {
        player.increaseStat(LANCASTER_TRADES, 1);
    }

    // A loot chest (or barrel...) opened for the first time (PlayerGeneratesContainerLootCriterionMixin), or a structure chest / barrel
    // with items placed in its template (LockableContainerBlockEntityMixin).
    public static void chestLooted(ServerPlayerEntity player) {
        player.increaseStat(CHESTS_LOOTED, 1);
    }

    // One second of Support reached one other player (Support).
    public static void supported(ServerPlayerEntity wearer) {
        wearer.increaseStat(SUPPORT_TIME, 1);
    }

    // Levels paid for an enchantment at the table (EnchantedItemCriterionMixin).
    public static void enchanted(ServerPlayerEntity player, int levels) {
        player.increaseStat(LEVELS_ENCHANTED, levels);
    }

    // A player killed a mining mob (MiningMobs).
    public static void miningMobKilled(ServerPlayerEntity player) {
        player.increaseStat(MINING_MOBS, 1);
    }

    // A log (wood, stem, bamboo block) stripped with an axe (AxeItemMixin).
    public static void stripped(ServerPlayerEntity player) {
        player.increaseStat(LOGS_STRIPPED, 1);
    }

    // Damage a Poison shield's poison did (ShieldEnchants).
    public static void shieldPoison(ServerPlayerEntity player, float damage) {
        player.increaseStat(SHIELD_POISON, Math.round(damage * TENTHS));
    }

    // An ender pearl took the player this far (EnderPearlEntityMixin).
    public static void pearl(ServerPlayerEntity player, double blocks) {
        player.increaseStat(PEARL_DISTANCE, (int) Math.round(blocks * CM));
    }

    private static void tick(ServerPlayerEntity player) {
        StatHandler stats = player.getStatHandler();
        if (player.hasStatusEffect(ModEffects.FREEZE)) {
            player.increaseStat(TIME_FROZEN, 1); // once a second
        }
        if (player.hasStatusEffect(ModEffects.GOLDEN_TOUCH)) {
            player.increaseStat(GOLDEN_TOUCH_TIME, 1);
        }
        SUMS.forEach((stat, sum) -> {
            int value = (int) Math.min(sum.applyAsLong(stats), Integer.MAX_VALUE);
            if (stats.getStat(Stats.CUSTOM, stat) != value) {
                stats.setStat(player, Stats.CUSTOM.getOrCreateStat(stat), value);
            }
        });
        for (Goal goal : ALL) {
            progress(player, goal, stats.getStat(Stats.CUSTOM, goal.stat()) / goal.unit());
        }
        ORES.forEach((ore, blocks) -> {
            if (blocks.stream().anyMatch(block -> stats.getStat(Stats.MINED, block) > 0)) {
                grant(player, "mining/miner", ore);
            }
        });
        if (ALL.stream().anyMatch(goal -> goal.advancement().startsWith("explorer/") && done(player, goal.advancement()))) {
            grant(player, EXPLORER, "explored");
        }
        if (ENCHANTER_CHILDREN.stream().anyMatch(child -> done(player, child))) {
            grant(player, ENCHANTER, "enchanted");
        }
        StatusEffectInstance speed = player.getStatusEffect(StatusEffects.SPEED), rower = player.getStatusEffect(ModEffects.ROWER);
        if (speed != null && speed.isInfinite() && rower != null) {
            grant(player, "potion/enhanced_abilities", "lifelong"); // both lifelong potions: Everlasting Swiftness + Rower
            if (speed.getAmplifier() >= 1 && rower.getAmplifier() >= 1) {
                grant(player, "potion/ultra_enhanced_abilities", "lifelong"); // their II versions
            }
        }
        int awake = stats.getStat(Stats.CUSTOM, Stats.TIME_SINCE_REST);
        if (awake >= LATE_NIGHTS) {
            grant(player, "other/late_nights", "awake");
        }
        if (awake >= NO_SLEEP_TILL_CHRISTMAS) {
            grant(player, "other/no_sleep_till_christmas", "awake");
        }
    }

    // Grants every step the count has reached that isn't granted yet.
    private static void progress(ServerPlayerEntity player, Goal goal, long count) {
        int reached = (int) Math.min(STEPS, count * STEPS / goal.total());
        AdvancementEntry advancement = reached == 0 ? null : player.getServer().getAdvancementLoader().get(Structuresexpanded.id(goal.advancement()));
        if (advancement == null) {
            return;
        }
        AdvancementProgress progress = player.getAdvancementTracker().getProgress(advancement);
        for (int step = 1; step <= reached && !progress.isDone(); step++) {
            if (!progress.getCriterionProgress("step_" + step).isObtained()) {
                player.getAdvancementTracker().grantCriterion(advancement, "step_" + step);
            }
        }
    }

    public static void grant(ServerPlayerEntity player, String path, String criterion) {
        AdvancementEntry advancement = player.getServer().getAdvancementLoader().get(Structuresexpanded.id(path));
        CriterionProgress progress = advancement == null ? null : player.getAdvancementTracker().getProgress(advancement).getCriterionProgress(criterion);
        if (progress != null && !progress.isObtained()) { // null: not one of its criteria
            player.getAdvancementTracker().grantCriterion(advancement, criterion);
        }
    }

    // Logs when the criteria code grants aren't the ones the advancement's JSON lists (a new wood or potion the JSON doesn't have yet).
    public static void checkCriteria(MinecraftServer server, String path, Collection<String> granted) {
        AdvancementEntry advancement = server.getAdvancementLoader().get(Structuresexpanded.id(path));
        Set<String> listed = advancement == null ? Set.of() : advancement.value().criteria().keySet();
        if (!listed.equals(new HashSet<>(granted))) {
            Structuresexpanded.LOGGER.warn("Advancement {}: code grants {}, the JSON lists {}", path, String.join(",", granted), String.join(",", listed));
        }
    }

    // path: one of ours, e.g. "explorer/teleporter" (also used for unlocked enchantment levels and brews).
    public static boolean done(ServerPlayerEntity player, String path) {
        AdvancementEntry advancement = player.getServer().getAdvancementLoader().get(Structuresexpanded.id(path));
        return advancement != null && player.getAdvancementTracker().getProgress(advancement).isDone();
    }

    private static <T> long sum(Stream<T> things, ToLongFunction<T> stat) {
        return things.mapToLong(stat).sum();
    }
}
