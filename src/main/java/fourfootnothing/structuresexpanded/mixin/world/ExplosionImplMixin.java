package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterShip;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageLock;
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

    // Explosions can't break a boss's structure while it lives (BossArenas), a nether cage's while a piglin lives
    // (entities still get hurt). Lancaster's locked chests do break, but empty.
    @Inject(method = "destroyBlocks", at = @At("HEAD"))
    private void structuresexpanded$protectCopperTemple(List<BlockPos> positions, CallbackInfo ci) {
        positions.removeIf(pos -> BossArenas.isProtected(this.world, pos) || NetherCageLock.isProtected(this.world, pos, 0));
        positions.forEach(pos -> LancasterShip.emptyIfLocked(this.world, pos));
    }
}
