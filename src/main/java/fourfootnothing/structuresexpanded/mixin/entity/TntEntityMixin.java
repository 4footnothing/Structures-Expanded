package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.underground.TntMinerZombieEntity;
import fourfootnothing.structuresexpanded.underground.TntMiners;
import net.minecraft.entity.TntEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(TntEntity.class)
public abstract class TntEntityMixin {

    // A TNT miner's thrown TNT keeps blocks with mobGriefing off.
    @ModifyArg(method = "explode", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;createExplosion(Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/damage/DamageSource;Lnet/minecraft/world/explosion/ExplosionBehavior;DDDFZLnet/minecraft/world/World$ExplosionSourceType;)V"), index = 8)
    private World.ExplosionSourceType structuresexpanded$minerTnt(World.ExplosionSourceType type) {
        TntEntity tnt = (TntEntity) (Object) this;
        return tnt.getOwner() instanceof TntMinerZombieEntity && tnt.getWorld() instanceof ServerWorld world ? TntMiners.blast(world, type) : type;
    }
}
