package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.AdvancementProgress;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.stat.StatFormatter;
import net.minecraft.stat.Stats;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Counting advancements: each has 10 "impossible" criteria (step_1..step_10) granted here as the count passes each tenth,
// so the tab shows x/10 progress. The exact counts are custom statistics (Statistics > General):
// blocks fertilised with Fertiliser boots (In The Fertilizing Business, 1,000) and logs picked up (Logging Co. 10,000,
// Deforestation 100,000, No More Trees 1,000,000; the sum of vanilla's picked-up stats for #minecraft:logs, so old pickups count),
// trades with Lancaster (Lancaster's Trader 25, Lancaster's Co-Trader 75) and seconds spent frozen (Freeze! Don't Move, 60 in all).
public class ProgressAdvancements {

    public static final Identifier FERTILIZED = Structuresexpanded.id("blocks_fertilized");
    public static final Identifier LOGS = Structuresexpanded.id("logs_collected");
    public static final Identifier LANCASTER_TRADES = Structuresexpanded.id("lancaster_trades");
    public static final Identifier TIME_FROZEN = Structuresexpanded.id("time_frozen"); // seconds
    private static final int STEPS = 10, LOG_CHECK_INTERVAL = 20;

    // The tab shows stat / total instead of x/10 (AdvancementWidgetMixin).
    public record Goal(String advancement, Identifier stat, long total) {
    }

    private static final Goal FERTILIZING = new Goal("outpost/fertilizing_business", FERTILIZED, 1_000);
    private static final Goal[] LOGGING = {new Goal("collection/logging_co", LOGS, 10_000), new Goal("collection/deforestation", LOGS, 100_000),
            new Goal("collection/no_more_trees", LOGS, 1_000_000)};
    private static final Goal[] LANCASTER = {new Goal("trade/lancasters_trader", LANCASTER_TRADES, 25), new Goal("trade/lancasters_co_trader", LANCASTER_TRADES, 75)};
    private static final Goal FROZEN = new Goal("potion/freeze_dont_move", TIME_FROZEN, 60);
    private static final Map<Identifier, Goal> GOALS = Stream.of(Stream.of(FERTILIZING, FROZEN), Stream.of(LOGGING), Stream.of(LANCASTER)).flatMap(goals -> goals)
            .collect(Collectors.toMap(goal -> Structuresexpanded.id(goal.advancement()), goal -> goal));

    @Nullable
    public static Goal goal(Identifier advancement) {
        return GOALS.get(advancement);
    }

    public static void register() {
        for (Identifier stat : new Identifier[]{FERTILIZED, LOGS, LANCASTER_TRADES, TIME_FROZEN}) {
            Registry.register(Registries.CUSTOM_STAT, stat, stat);
            Stats.CUSTOM.getOrCreateStat(stat, StatFormatter.DEFAULT);
        }
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % LOG_CHECK_INTERVAL == 0) {
                server.getPlayerManager().getPlayerList().forEach(ProgressAdvancements::countLogs);
                server.getPlayerManager().getPlayerList().forEach(ProgressAdvancements::countFrozen); // LOG_CHECK_INTERVAL is a second
            }
        });
    }

    // Fertiliser boots bone mealed this many blocks.
    public static void fertilized(ServerPlayerEntity player, int blocks) {
        player.increaseStat(FERTILIZED, blocks);
        progress(player, FERTILIZING, player.getStatHandler().getStat(Stats.CUSTOM, FERTILIZED));
    }

    // A trade with Lancaster (LancasterBoss).
    public static void lancasterTrade(ServerPlayerEntity player) {
        player.increaseStat(LANCASTER_TRADES, 1);
        long trades = player.getStatHandler().getStat(Stats.CUSTOM, LANCASTER_TRADES);
        for (Goal goal : LANCASTER) {
            progress(player, goal, trades);
        }
    }

    private static void countFrozen(ServerPlayerEntity player) {
        if (player.hasStatusEffect(ModEffects.FREEZE)) {
            player.increaseStat(TIME_FROZEN, 1);
            progress(player, FROZEN, player.getStatHandler().getStat(Stats.CUSTOM, TIME_FROZEN));
        }
    }

    private static void countLogs(ServerPlayerEntity player) {
        long logs = 0;
        for (RegistryEntry<Item> log : Registries.ITEM.iterateEntries(ItemTags.LOGS)) {
            logs += player.getStatHandler().getStat(Stats.PICKED_UP, log.value());
        }
        int shown = (int) Math.min(logs, Integer.MAX_VALUE);
        if (player.getStatHandler().getStat(Stats.CUSTOM, LOGS) != shown) {
            player.getStatHandler().setStat(player, Stats.CUSTOM.getOrCreateStat(LOGS), shown);
        }
        for (Goal goal : LOGGING) {
            progress(player, goal, logs);
        }
    }

    // Grants every step the count has reached that isn't granted yet.
    private static void progress(ServerPlayerEntity player, Goal goal, long count) {
        int reached = (int) Math.min(STEPS, count * STEPS / goal.total());
        if (reached == 0) {
            return;
        }
        AdvancementEntry advancement = player.getServer().getAdvancementLoader().get(Structuresexpanded.id(goal.advancement()));
        if (advancement == null) {
            return;
        }
        AdvancementProgress progress = player.getAdvancementTracker().getProgress(advancement);
        for (int step = 1; step <= reached; step++) {
            String criterion = "step_" + step;
            if (!progress.getCriterionProgress(criterion).isObtained()) {
                player.getAdvancementTracker().grantCriterion(advancement, criterion);
            }
        }
    }
}
