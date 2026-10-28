package fourfootnothing.structuresexpanded.effect;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.server.network.ServerPlayerEntity;

// Players tagged copper_fatigue (inside Copperca's temple, set by the fatigue_add / fatigue_remove functions) have Degradation.
// Re-applied if it's removed (e.g. milk) while still inside; taken off once they leave.
public class TempleDegradation {

    public static final String TAG = "copper_fatigue";
    private static final int CHECK_INTERVAL = 10;

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % CHECK_INTERVAL != 0) {
                return;
            }
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                boolean inside = player.getCommandTags().contains(TAG);
                StatusEffectInstance current = player.getStatusEffect(ModEffects.DEGRADATION);
                if (inside && current == null) {
                    player.addStatusEffect(new StatusEffectInstance(ModEffects.DEGRADATION, StatusEffectInstance.INFINITE, 0, false, false, true));
                } else if (!inside && current != null && current.isInfinite()) {
                    player.removeStatusEffect(ModEffects.DEGRADATION);
                }
            }
        });
    }
}
