package fourfootnothing.structuresexpanded.command;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

// /structuresexpanded debug [on|off]: while on, chat shows how long things take: every command a player runs that takes a millisecond or
// more (CommandManagerMixin), the searches that finish on their own thread afterwards (lush cave tops, structure map, locator books) and every
// vanilla structure / biome search (/locate, eyes of ender, explorer maps, dolphins: LocateStructureTimingMixin, LocateBiomeTimingMixin).
// Ops also get the live DebugOverlay line. Off on every start.
public class DebugCommand {

    private static volatile boolean on;
    private static boolean reportsLater;

    public static void register() {
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            on = false;
            DebugOverlay.reset(true);
        });
        DebugOverlay.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal(Structuresexpanded.MOD_ID)
                        .then(CommandManager.literal("debug").requires(source -> source.hasPermissionLevel(2))
                                .executes(context -> show(context.getSource()))
                                .then(CommandManager.literal("on").executes(context -> set(context.getSource(), true)))
                                .then(CommandManager.literal("off").executes(context -> set(context.getSource(), false))))));
    }

    private static int set(ServerCommandSource source, boolean value) {
        if (value != on) {
            DebugOverlay.reset(false);
        }
        on = value;
        return show(source);
    }

    private static int show(ServerCommandSource source) {
        source.sendFeedback(() -> Text.literal("Structures Expanded debug is " + (on ? "on" : "off")), false);
        return on ? 1 : 0;
    }

    public static void report(ServerCommandSource source, String what, long millis) {
        if (on) {
            source.sendFeedback(() -> Text.literal("[debug] " + what + " took " + millis + " ms").formatted(Formatting.GRAY), false);
        }
    }

    // Searches the game runs itself as well as for commands (/locate, eyes of ender, explorer maps): to every op online.
    public static void reportToOps(MinecraftServer server, String what, long millis) {
        if (on && millis > 0) {
            Text text = Text.literal("[debug] " + what + " took " + millis + " ms").formatted(Formatting.GRAY);
            server.execute(() -> server.getPlayerManager().getPlayerList().stream().filter(player -> player.hasPermissionLevel(2))
                    .forEach(player -> player.sendMessage(text, false)));
        }
    }

    // "village_plains", or the first two and how many more.
    public static String names(RegistryEntryList<?> entries) {
        List<String> names = entries.stream().map(DebugCommand::name).toList();
        return names.size() <= 2 ? String.join(", ", names) : names.get(0) + ", " + names.get(1) + " +" + (names.size() - 2);
    }

    public static String name(RegistryEntry<?> entry) {
        return entry.getKey().map(key -> key.getValue().getNamespace().equals("minecraft") ? key.getValue().getPath() : key.getValue().toString()).orElse("?");
    }

    // The running command carries on on its own thread and reports when that ends, so CommandManagerMixin doesn't report it too.
    public static void reportsLater() {
        reportsLater = on;
    }

    public static boolean takeReportsLater() {
        boolean later = reportsLater;
        reportsLater = false;
        return later;
    }

    public static boolean isOn() {
        return on;
    }
}
