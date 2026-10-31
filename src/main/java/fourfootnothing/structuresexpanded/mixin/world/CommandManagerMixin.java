package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.brigadier.ParseResults;
import fourfootnothing.structuresexpanded.command.DebugCommand;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(CommandManager.class)
public abstract class CommandManagerMixin {

    // Debug mode: how long a player's command held the server up, vanilla ones (/locate, /place...) included.
    @WrapMethod(method = "execute(Lcom/mojang/brigadier/ParseResults;Ljava/lang/String;)V")
    private void structuresexpanded$timeCommand(ParseResults<ServerCommandSource> parsed, String command, Operation<Void> original) {
        if (!DebugCommand.isOn()) {
            original.call(parsed, command);
            return;
        }
        long started = System.currentTimeMillis();
        original.call(parsed, command);
        long took = System.currentTimeMillis() - started;
        if (!DebugCommand.takeReportsLater() && took > 0 && parsed.getContext().getSource().isExecutedByPlayer()) {
            DebugCommand.report(parsed.getContext().getSource(), "/" + command, took);
        }
    }
}
