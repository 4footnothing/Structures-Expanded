package fourfootnothing.structuresexpanded.boss;

import com.mojang.serialization.Codec;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// A list kept on a world and saved with it: a boss's attacks under way, so they go on after a reload. Create it in a static field of a
// class loaded at startup (an unknown attachment type is dropped on load).
public final class SavedList<T> {

    public static final Codec<Set<UUID>> UUIDS = Uuids.INT_STREAM_CODEC.listOf().xmap(list -> (Set<UUID>) new HashSet<>(list), List::copyOf);

    private final AttachmentType<List<T>> type;

    public SavedList(String id, Codec<T> codec) {
        type = AttachmentRegistry.createPersistent(Structuresexpanded.id(id), codec.listOf().xmap(list -> (List<T>) new ArrayList<>(list), list -> list));
    }

    public List<T> of(ServerWorld world) {
        return world.getAttachedOrCreate(type, ArrayList::new);
    }

    // Its boss (or a minion of it) is unloaded or its fight paused: its attacks wait.
    public static boolean waits(ServerWorld world, UUID owner) {
        Entity entity = world.getEntity(owner);
        return entity == null || BossSaves.isPaused(owner) || entity.getCommandTags().contains(BossSaves.PAUSED_TAG);
    }
}
