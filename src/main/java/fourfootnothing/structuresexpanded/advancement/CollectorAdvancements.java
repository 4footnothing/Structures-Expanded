package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.advancement.AdvancementManager;
import net.minecraft.advancement.PlacedAdvancement;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;

// The Collector branch (claude-notes/gen_collector_dec5.js writes it). Collector, Tools, Flora And Fauna, For A Museum, Express Yourself and Buffs & Debuffs
// come with the first advancement done anywhere under them (checked every second, so ones done before count too). Gotta Catch Them All:
// each mob type held on the player's lead (every second). Ride Till I Cant No More: each mob type the player sits on (every second). Art Collection: each painting kind the player hangs (DecorationItemMixin; a broken
// painting always drops as a plain one, so the kinds can't be collected as items).
public final class CollectorAdvancements {

    private static final List<String> GROUPS = List.of("collector/tools", "collector/flora_and_fauna", "collector/for_a_museum", "collector/express_yourself", "collector/buffs_and_debuffs", "collector/collector");
    private static final int INTERVAL = 20;
    private static final double LEAD = 16; // blocks: past any lead's snapping distance

    private CollectorAdvancements() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % INTERVAL == 0) {
                server.getPlayerManager().getPlayerList().forEach(CollectorAdvancements::tick);
            }
        });
    }

    private static void tick(ServerPlayerEntity player) {
        for (MobEntity mob : player.getWorld().getEntitiesByClass(MobEntity.class, player.getBoundingBox().expand(LEAD), mob -> mob.getLeashHolder() == player)) {
            ProgressAdvancements.grant(player, "collector/gotta_catch_them_all", EntityType.getId(mob.getType()).getPath());
        }
        if (player.getVehicle() instanceof MobEntity mount) {
            ProgressAdvancements.grant(player, "collector/ride_till_i_cant_no_more", EntityType.getId(mount.getType()).getPath());
        }
        AdvancementManager manager = player.getServer().getAdvancementLoader().getManager();
        for (String group : GROUPS) {
            PlacedAdvancement placed = manager.get(Structuresexpanded.id(group));
            if (placed != null && !done(player, placed) && anyDone(player, placed.getChildren())) {
                ProgressAdvancements.grant(player, group, "collected");
            }
        }
    }

    private static boolean anyDone(ServerPlayerEntity player, Iterable<PlacedAdvancement> advancements) {
        for (PlacedAdvancement advancement : advancements) {
            if (done(player, advancement) || anyDone(player, advancement.getChildren())) {
                return true;
            }
        }
        return false;
    }

    private static boolean done(ServerPlayerEntity player, PlacedAdvancement advancement) {
        return player.getAdvancementTracker().getProgress(advancement.getAdvancementEntry()).isDone();
    }

    public static void hung(ServerPlayerEntity player, PaintingEntity painting) {
        painting.getVariant().getKey().ifPresent(key -> ProgressAdvancements.grant(player, "collector/art_collection", key.getValue().getPath()));
    }
}
