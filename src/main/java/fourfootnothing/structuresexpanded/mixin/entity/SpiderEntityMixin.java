package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fourfootnothing.structuresexpanded.world.ModBiomes;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.world.ServerWorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Webbed caves: 1 natural spider in 16 gets a skeleton rider (spiders are 80% of the spawns there, so 5% are jockeys), cave spiders none.
@Mixin(SpiderEntity.class)
public abstract class SpiderEntityMixin {

    @ModifyExpressionValue(method = "initialize", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/random/Random;nextInt(I)I", ordinal = 0))
    private int structuresexpanded$webbedJockeys(int roll, ServerWorldAccess world, net.minecraft.world.LocalDifficulty difficulty, SpawnReason reason) {
        SpiderEntity spider = (SpiderEntity) (Object) this;
        if (reason != SpawnReason.NATURAL || !world.getBiome(spider.getBlockPos()).matchesKey(ModBiomes.WEBBED_CAVES)) {
            return roll;
        }
        return spider.getType() == EntityType.SPIDER && world.getRandom().nextInt(16) == 0 ? 0 : 1; // 0: vanilla adds the rider
    }
}
