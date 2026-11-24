package fourfootnothing.structuresexpanded.mixin.client.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WeatherRendering;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import java.util.ArrayList;
import java.util.List;

// Heavy rain in the jungles (all of them: BiomeTags.IS_JUNGLE, the montane jungle too): while the camera is in one, the rain is drawn
// twice (a second set of streaks, scrolled elsewhere), twice the splashes land, and the rain sound plays again a little lower and
// louder, so it sounds like more rain. Client only, it changes nothing in the world.
@Mixin(WeatherRendering.class)
public abstract class WeatherRenderingMixin {

    private static final int OFFSET = 4_801; // ticks: where the second layer's streaks are in their scroll

    // A second set of rain columns, built as at another tick: their streaks sit elsewhere in the scroll (snow left as it is).
    @WrapOperation(method = "renderPrecipitation(Lnet/minecraft/world/World;Lnet/minecraft/client/render/VertexConsumerProvider;IFLnet/minecraft/util/math/Vec3d;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WeatherRendering;buildPrecipitationPieces(Lnet/minecraft/world/World;IFLnet/minecraft/util/math/Vec3d;ILjava/util/List;Ljava/util/List;)V"))
    private void structuresexpanded$heavyRain(WeatherRendering self, World world, int ticks, float tickProgress, Vec3d camera, int radius, List<?> rain, List<?> snow,
                                              Operation<Void> original) {
        original.call(self, world, ticks, tickProgress, camera, radius, rain, snow);
        if (!rain.isEmpty() && heavy(world, BlockPos.ofFloored(camera))) {
            original.call(self, world, ticks + OFFSET, tickProgress, camera, radius, rain, new ArrayList<>());
        }
    }

    @ModifyConstant(method = "addParticlesAndSound", constant = @Constant(floatValue = 100.0F))
    private float structuresexpanded$heavySplashes(float splashes, ClientWorld world, Camera camera, int ticks, ParticlesMode mode) {
        return heavy(world, camera.getBlockPos()) ? splashes * 2 : splashes;
    }

    @WrapOperation(method = "addParticlesAndSound", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/world/ClientWorld;playSoundAtBlockCenterClient(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/sound/SoundEvent;Lnet/minecraft/sound/SoundCategory;FFZ)V"))
    private void structuresexpanded$heavySound(ClientWorld world, BlockPos pos, SoundEvent sound, SoundCategory category, float volume, float pitch, boolean distance,
                                               Operation<Void> original, @Local(argsOnly = true) Camera camera) {
        original.call(world, pos, sound, category, volume, pitch, distance);
        if (heavy(world, camera.getBlockPos())) {
            original.call(world, pos, sound, category, volume * 1.2F, pitch * 0.8F, distance);
        }
    }

    private static boolean heavy(World world, BlockPos pos) {
        return world != null && world.getBiome(pos).isIn(BiomeTags.IS_JUNGLE) && MinecraftClient.getInstance().world == world;
    }
}
