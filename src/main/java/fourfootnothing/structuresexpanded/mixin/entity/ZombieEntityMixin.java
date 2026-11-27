package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.backport.CamelHuskJockey;
import fourfootnothing.structuresexpanded.underground.MiningMobs;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ZombieEntity.class)
public abstract class ZombieEntityMixin {

    // Mining zombies get their gear, after vanilla's own.
    @Inject(method = "initialize", at = @At("TAIL"))
    private void structuresexpanded$miningZombies(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data, CallbackInfoReturnable<EntityData> cir) {
        ZombieEntity zombie = (ZombieEntity) (Object) this;
        MiningMobs.spawned(zombie);
        CamelHuskJockey.spawned(zombie, world, difficulty, reason); // husks: now and then on a camel husk
    }
}
