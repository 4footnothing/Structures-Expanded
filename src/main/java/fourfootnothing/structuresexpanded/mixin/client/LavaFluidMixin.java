package fourfootnothing.structuresexpanded.mixin.client;

import fourfootnothing.structuresexpanded.world.ModBiomes;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.LavaFluid;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Hot spring steam: lava open to the sky in the lava pools biome sends up drifting white smoke now and then (client display ticks).
@Mixin(LavaFluid.class)
public class LavaFluidMixin {

    @Inject(method = "randomDisplayTick", at = @At("HEAD"))
    private void structuresexpanded$steam(World world, BlockPos pos, FluidState state, Random random, CallbackInfo ci) {
        if (random.nextFloat() >= 0.3F || !state.isStill() || !world.getBlockState(pos.up()).isAir() || !world.getBiome(pos).matchesKey(ModBiomes.LAVA_POOLS)) {
            return;
        }
        double x = pos.getX() + random.nextDouble(), y = pos.getY() + 1, z = pos.getZ() + random.nextDouble();
        world.addImportantParticleClient(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, x, y, z, 0, 0.04, 0); // tall, slow plumes
        if (random.nextBoolean()) {
            world.addParticleClient(ParticleTypes.WHITE_SMOKE, x, y + 0.2, z, 0, 0.03, 0); // wisps at the surface
        }
    }
}
