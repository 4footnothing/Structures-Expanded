package fourfootnothing.structuresexpanded.mixin.block;

import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import net.minecraft.block.BlockState;
import net.minecraft.block.SnowBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LightType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SnowBlock.class)
public class SnowBlockMixin {

    // Snow layers in an ice spire don't melt by its lanterns, glowstone and sea lanterns (light checked first: the spire lookup only when it would).
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$keepSpireSnow(BlockState state, ServerWorld world, BlockPos pos, Random random, CallbackInfo ci) {
        if (world.getLightLevel(LightType.BLOCK, pos) > 11 && IllusionerBoss.inSpire(world, pos)) {
            ci.cancel();
        }
    }
}
