package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.underground.RedHusks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ServerWorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Husks need the sky over them to spawn; in the desert caves they don't (RedHusks.huskMaySpawn).
@Mixin(HuskEntity.class)
public abstract class HuskEntityMixin {

    @ModifyReturnValue(method = "canSpawn", at = @At("RETURN"))
    private static boolean structuresexpanded$desertCaves(boolean allowed, EntityType<HuskEntity> type, ServerWorldAccess world, SpawnReason reason, BlockPos pos, Random random) {
        return allowed || RedHusks.huskMaySpawn(world, reason, pos);
    }
}
