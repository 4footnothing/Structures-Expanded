package fourfootnothing.structuresexpanded.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.world.ModBiomes;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientWorld.class)
public class ClientWorldMixin {

    // Creeks colour grass, leaves and water like the land round them: the nearest biome that isn't the creek, rings 4-16 blocks out.
    @WrapOperation(method = "calculateColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;getBiome(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/registry/entry/RegistryEntry;"))
    private RegistryEntry<Biome> structuresexpanded$creekColours(ClientWorld world, BlockPos pos, Operation<RegistryEntry<Biome>> original) {
        RegistryEntry<Biome> biome = original.call(world, pos);
        if (!biome.matchesKey(ModBiomes.CREEK)) {
            return biome;
        }
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int r = 4; r <= 16; r += 4) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    RegistryEntry<Biome> near = original.call(world, p.set(pos.getX() + dx * r, pos.getY(), pos.getZ() + dz * r));
                    if (!near.matchesKey(ModBiomes.CREEK)) {
                        return near;
                    }
                }
            }
        }
        return biome;
    }
}
