package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.underground.CaveZombies;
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

    // Natural spawns may become a mining mob (in a mineshaft) or a cave zombie (deep down), after vanilla's own gear.
    @Inject(method = "initialize", at = @At("TAIL"))
    private void structuresexpanded$undergroundZombies(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data, CallbackInfoReturnable<EntityData> cir) {
        ZombieEntity zombie = (ZombieEntity) (Object) this;
        if (!MiningMobs.spawned(zombie, world, reason)) {
            CaveZombies.spawned(zombie, world, reason);
        }
    }
}
