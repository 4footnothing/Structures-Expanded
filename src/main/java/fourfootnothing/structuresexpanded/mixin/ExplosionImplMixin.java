package fourfootnothing.structuresexpanded.mixin;

import fourfootnothing.structuresexpanded.event.BossArenas;
import fourfootnothing.structuresexpanded.event.LancasterShip;
import fourfootnothing.structuresexpanded.event.NetherCageLock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.explosion.ExplosionImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ExplosionImpl.class)
public abstract class ExplosionImplMixin {

    @Shadow
    @Final
    private ServerWorld world;

    // Explosions can't break a boss's structure while it lives (BossArenas), a nether cage's while a piglin lives,
    // nor Lancaster's locked chests (entities still get hurt).
    @Inject(method = "destroyBlocks", at = @At("HEAD"))
    private void structuresexpanded$protectCopperTemple(List<BlockPos> positions, CallbackInfo ci) {
        positions.removeIf(pos -> BossArenas.isProtected(this.world, pos) || NetherCageLock.isProtected(this.world, pos, 0)
                || LancasterShip.isLocked(this.world, pos));
    }
}
