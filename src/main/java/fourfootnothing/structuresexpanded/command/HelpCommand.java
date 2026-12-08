package fourfootnothing.structuresexpanded.command;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

// /structuresexpanded help (anyone): one line on each of the mod's commands they can use (click one to put it in the chat box). Everything else is ops only.
public class HelpCommand {

    private record Entry(String usage, String suggest, String info, boolean op) {

        Entry(String usage, String suggest, String info) {
            this(usage, suggest, info, true);
        }
    }

    private static final List<Entry> COMMANDS = List.of(
            new Entry("/structuresexpanded help", "/structuresexpanded help", "this list", false),
            new Entry("/structuresexpanded map structure <all|vanilla|modded|group|structure> [size]", "/structuresexpanded map structure ",
                    "map where structures generate as a web page: modded = Structures Expanded only, vanilla = Minecraft only, all = both, or one group (e.g. outpost) or structure (size x size blocks, default 50000)"),
            new Entry("/structuresexpanded map biome [size]", "/structuresexpanded map biome ", "map of the biomes around you as a web page: surface, underground and deep layers (size x size blocks, default 20000)"),
            new Entry("/structuresexpanded locator [1|2|3]", "/structuresexpanded locator ", "how many nearest structures locator books list (default 1)"),
            new Entry("/structuresexpanded locator timeout [seconds]", "/structuresexpanded locator timeout ", "how long a locator book searches before giving up (default 120; crouch and use the book to cancel a search)"),
            new Entry("/structuresexpanded summon scout <alexnoseder|illusioner>", "/structuresexpanded summon scout ", "spawn a scout party in front of you"),
            new Entry("/structuresexpanded summon boss <boss>", "/structuresexpanded summon boss ",
                    "summon a boss where you stand: Copperca, the Pupil, Illagossa and The Illusioner only inside their own structure once its boss is dead (its blocks are put back, not its loot or mobs); the rest anywhere (Lancaster with no ship chests, the piglins each on their own)"),
            new Entry("/structuresexpanded summon mob <mob>", "/structuresexpanded summon mob ", "summon one of the mod's other mobs where you stand"),
            new Entry("/structuresexpanded bossphase <boss> <phase>", "/structuresexpanded bossphase ", "put the nearest boss (within 45 blocks) in that phase, for testing: copperca, golem, alexnoseder, raverphalas, nether_cage, pupil, lancaster, illagossa, illusioner, withered, mother_spider, slime_king (5 = the true king)"),
            new Entry("/structuresexpanded debug [on|off]", "/structuresexpanded debug ", "show how many ms commands and searches take, with live server tick time, chunk generation and boss phase + HP (default off, resets on restart)"));

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal(Structuresexpanded.MOD_ID)
                        .then(CommandManager.literal("help").executes(context -> {
                            context.getSource().sendFeedback(() -> Text.literal("Structures Expanded commands:").formatted(Formatting.GOLD), false);
                            boolean op = context.getSource().hasPermissionLevel(2);
                            for (Entry entry : COMMANDS) {
                                if (entry.op() && !op) {
                                    continue;
                                }
                                context.getSource().sendFeedback(() -> Text.literal(entry.usage())
                                        .styled(style -> style.withColor(Formatting.YELLOW).withClickEvent(new ClickEvent.SuggestCommand(entry.suggest())))
                                        .append(Text.literal(" - " + entry.info()).formatted(Formatting.GRAY)), false);
                            }
                            return COMMANDS.size();
                        }))));
    }
}
