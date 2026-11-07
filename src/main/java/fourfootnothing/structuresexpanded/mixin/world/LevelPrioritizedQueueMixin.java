package fourfootnothing.structuresexpanded.mixin.world;

import net.minecraft.server.world.LevelPrioritizedQueue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelPrioritizedQueue.class)
public class LevelPrioritizedQueueMixin {

    // Player chunk loading queues by distance; past ~45 chunks (only with RenderDistance.MAX) that's beyond the queue's last level and add() would throw.
    @ModifyVariable(method = "add", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int structuresexpanded$clampAdd(int level) {
        return Math.min(level, LevelPrioritizedQueue.LEVEL_COUNT - 1);
    }

    @ModifyVariable(method = "updateLevel", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int structuresexpanded$clampFrom(int level) {
        return Math.min(level, LevelPrioritizedQueue.LEVEL_COUNT - 1);
    }

    @ModifyVariable(method = "updateLevel", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int structuresexpanded$clampTo(int level) {
        return Math.min(level, LevelPrioritizedQueue.LEVEL_COUNT - 1);
    }
}
