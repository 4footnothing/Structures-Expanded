package fourfootnothing.structuresexpanded.command;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

// /structuresexpanded help: one line on each of the mod's commands (click one to put it in the chat box).
public class HelpCommand {

    private record Entry(String usage, String suggest, String info) {
    }

    private static final List<Entry> COMMANDS = List.of(
            new Entry("/structuresexpanded help", "/structuresexpanded help", "this list"),
            new Entry("/structuresexpanded map <mod|vanilla|all|group|structure> [size]", "/structuresexpanded map ",
                    "map where structures generate as a web page: mod = Structures Expanded only, vanilla = Minecraft only, all = both (size x size blocks, default 50000)"),
            new Entry("/structuresexpanded biomemap [size]", "/structuresexpanded biomemap ", "map of the biomes around you as a web page: surface, underground and deep layers (size x size blocks, default 20000)"),
            new Entry("/structuresexpanded locator [1|2|3]", "/structuresexpanded locator ", "how many nearest structures locator books list (default 3)"),
            new Entry("/structuresexpanded scout <alexnoseder|illusioner>", "/structuresexpanded scout ", "spawn a scout party in front of you"),
            new Entry("/structuresexpanded bossphase <boss> <phase>", "/structuresexpanded bossphase ", "put the nearest boss (within 45 blocks) in that phase, for testing: copperca, golem, alexnoseder, raverphalas, nether_cage, pupil, lancaster, illagossa, illusioner, withered, mother_spider, slime_king (5 = the true king)"),
            new Entry("/structuresexpanded debug [on|off]", "/structuresexpanded debug ", "show how many ms commands and searches take, with live server tick time, chunk generation and boss phase + HP (default off, resets on restart)"));

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal(Structuresexpanded.MOD_ID).requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("help").executes(context -> {
                            context.getSource().sendFeedback(() -> Text.literal("Structures Expanded commands:").formatted(Formatting.GOLD), false);
                            for (Entry entry : COMMANDS) {
                                context.getSource().sendFeedback(() -> Text.literal(entry.usage())
                                        .styled(style -> style.withColor(Formatting.YELLOW).withClickEvent(new ClickEvent.SuggestCommand(entry.suggest())))
                                        .append(Text.literal(" - " + entry.info()).formatted(Formatting.GRAY)), false);
                            }
                            return COMMANDS.size();
                        }))));
    }
}
