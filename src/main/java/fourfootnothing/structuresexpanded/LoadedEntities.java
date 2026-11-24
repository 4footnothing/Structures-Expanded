package fourfootnothing.structuresexpanded;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The loaded entities of one class, per world, kept up to date by the load / unload events: for handlers that look at a few kinds of
// mob every tick, where world.getEntitiesByType without a box walks every entity in the world. Server thread only.
public final class LoadedEntities<T extends Entity> {

    private final Map<ServerWorld, Set<T>> byWorld = new HashMap<>();

    // Call while the mod initialises.
    public static <T extends Entity> LoadedEntities<T> of(Class<T> type) {
        LoadedEntities<T> tracker = new LoadedEntities<>();
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (type.isInstance(entity)) {
                tracker.byWorld.computeIfAbsent(world, w -> new LinkedHashSet<>()).add(type.cast(entity));
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            Set<T> loaded = type.isInstance(entity) ? tracker.byWorld.get(world) : null;
            if (loaded != null) {
                loaded.remove(entity);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> tracker.byWorld.clear());
        return tracker;
    }

    // A copy, so the caller may remove or spawn entities while going through it.
    public List<T> in(ServerWorld world) {
        Set<T> loaded = byWorld.get(world);
        return loaded == null || loaded.isEmpty() ? List.of() : List.copyOf(loaded);
    }
}
