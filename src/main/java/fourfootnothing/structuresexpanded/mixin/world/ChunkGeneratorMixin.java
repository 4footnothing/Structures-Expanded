package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fourfootnothing.structuresexpanded.structure.SameTypeSpacing;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.StructureSet;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.noise.NoiseConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A spot of a structure set skips one of our structures when a neighbouring spot gets the same one (SameTypeSpacing).
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {

    @WrapOperation(method = "method_41041", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/chunk/ChunkGenerator;trySetStructureStart(Lnet/minecraft/structure/StructureSet$WeightedEntry;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/registry/DynamicRegistryManager;Lnet/minecraft/world/gen/noise/NoiseConfig;Lnet/minecraft/structure/StructureTemplateManager;JLnet/minecraft/world/chunk/Chunk;Lnet/minecraft/util/math/ChunkPos;Lnet/minecraft/util/math/ChunkSectionPos;Lnet/minecraft/registry/RegistryKey;)Z"))
    private boolean structuresexpanded$spaced(ChunkGenerator generator, StructureSet.WeightedEntry entry, StructureAccessor accessor, DynamicRegistryManager registries,
                                              NoiseConfig noise, StructureTemplateManager templates, long seed, Chunk chunk, ChunkPos pos, ChunkSectionPos section,
                                              RegistryKey<World> world, Operation<Boolean> original, @Local(argsOnly = true) RegistryEntry<StructureSet> set,
                                              @Local(argsOnly = true) StructurePlacementCalculator calculator) {
        if (SameTypeSpacing.tooClose(generator, set, entry.structure(), calculator, noise, chunk, pos)) {
            return false;
        }
        return original.call(generator, entry, accessor, registries, noise, templates, seed, chunk, pos, section, world);
    }
}
