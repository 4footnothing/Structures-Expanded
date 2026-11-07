package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.RenderDistance;
import net.minecraft.server.world.ServerChunkLoadingManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ServerChunkLoadingManager.class)
public class ServerChunkLoadingManagerMixin {

    // view distance clamp 2-32 -> 2-64
    @ModifyConstant(method = "setViewDistance", constant = @Constant(intValue = 32))
    private int structuresexpanded$maxViewDistance(int max) {
        return RenderDistance.MAX;
    }
}
