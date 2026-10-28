package fourfootnothing.structuresexpanded.boss.golem;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.world.VillagerCompoundVillage;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// The Golem dies: a marker is left where he fell. Each player hears his old slow tune (GOLEM_VICTORY) once, the first time they're in
// that villager compound afterwards. Who has heard it is kept as tags on the marker, so it survives restarts.
public class GolemVictoryMusic {

    private static final String CLEARED_TAG = "villager_compound_cleared";
    private static final String HEARD_PREFIX = "heard_";
    private static final double RANGE = 128; // the marker is looked for this far (a compound is smaller)
    private static final int TUNE_TICKS = 3 * 16 * 8 + 20; // GOLEM_VICTORY: 3 ticks a step, 8 bars of 16, + a second
    private static final Map<UUID, Long> PLAYING = new HashMap<>(); // player -> world time the tune is over

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (GolemBoss.isGolem(entity) && entity.getWorld() instanceof ServerWorld world) {
                CoppercaDisplays.run(world, entity.getPos(), "summon minecraft:marker ~ ~ ~ {Tags:[\"" + CLEARED_TAG + "\"]}");
            }
        });
    }

    public static void clear() {
        PLAYING.clear();
    }

    // True while this player should hear it (every few ticks from StructureBosses.musicFor). Leaving the compound fades it out.
    public static boolean playing(ServerPlayerEntity player) {
        ServerWorld world = (ServerWorld) player.getWorld();
        if (!VillagerCompoundVillage.contains(world, player.getBlockPos())) {
            return false;
        }
        Long end = PLAYING.get(player.getUuid());
        if (end != null && world.getTime() < end) {
            return true;
        }
        PLAYING.remove(player.getUuid());
        String heard = HEARD_PREFIX + player.getUuidAsString();
        for (Entity marker : world.getEntitiesByType(EntityType.MARKER, player.getBoundingBox().expand(RANGE),
                marker -> marker.getCommandTags().contains(CLEARED_TAG) && !marker.getCommandTags().contains(heard))) {
            marker.addCommandTag(heard);
            PLAYING.put(player.getUuid(), world.getTime() + TUNE_TICKS);
            return true;
        }
        return false;
    }
}
