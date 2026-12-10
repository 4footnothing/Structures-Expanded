package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterShip;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageLock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public abstract class WorldMixin {

    // Mob griefing (withers, ravagers, silverfish, projectiles...) can't break a boss's structure while it lives (or a nether cage); its own boss still can.
    // A locked container on Lancaster's ship breaks with nothing inside, as in an explosion.
    @Inject(method = "breakBlock(Lnet/minecraft/util/math/BlockPos;ZLnet/minecraft/entity/Entity;I)Z", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$noMobGriefInArenas(BlockPos pos, boolean drop, Entity breaker, int maxUpdateDepth, CallbackInfoReturnable<Boolean> cir) {
        if (breaker == null || breaker instanceof PlayerEntity || StructureBosses.isStructureBoss(breaker) || !((Object) this instanceof ServerWorld world)) {
            return;
        }
        if (BossArenas.isProtected(world, pos) || NetherCageLock.isProtected(world, pos, 0)) {
            cir.setReturnValue(false);
            return;
        }
        LancasterShip.emptyIfLocked(world, pos);
    }
}
