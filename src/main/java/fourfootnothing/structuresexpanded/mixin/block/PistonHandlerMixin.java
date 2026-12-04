package fourfootnothing.structuresexpanded.mixin.block;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.boss.ArenaPistons;
import net.minecraft.block.piston.PistonHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PistonHandler.class)
public abstract class PistonHandlerMixin {

    @Shadow
    @Final
    private World world;
    @Shadow
    @Final
    private BlockPos posFrom;
    @Shadow
    @Final
    private boolean retracted; // true when extending
    @Shadow
    @Final
    private BlockPos posTo;

    // A boss's structure (or a locked nether cage): the push fails, like against obsidian (ArenaPistons).
    @ModifyReturnValue(method = "calculatePush", at = @At("RETURN"))
    private boolean structuresexpanded$guardArenas(boolean movable) {
        return movable && !ArenaPistons.refuses(world, posFrom, (PistonHandler) (Object) this, retracted ? posTo : null);
    }
}
