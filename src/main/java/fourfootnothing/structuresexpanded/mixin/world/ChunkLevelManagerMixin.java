package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.RenderDistance;
import net.minecraft.server.world.ChunkLevelManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ChunkLevelManager.class)
public class ChunkLevelManagerMixin {

    // the player-loading tracker only reaches 32 chunks; chunks past it would never get a ticket
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 32))
    private int structuresexpanded$trackFarther(int max) {
        return RenderDistance.MAX;
    }
}
