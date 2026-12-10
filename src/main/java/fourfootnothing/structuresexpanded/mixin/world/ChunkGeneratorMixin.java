package fourfootnothing.structuresexpanded.mixin.world;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import fourfootnothing.structuresexpanded.locator.KnownSpots;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.structure.CreekClearance;
import fourfootnothing.structuresexpanded.structure.SameTypeSpacing;
import fourfootnothing.structuresexpanded.world.StructureClearance;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.StructureSet;
import net.minecraft.structure.StructureStart;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

// A spot of a structure set skips one of our structures when a neighbouring spot gets the same one (SameTypeSpacing), or when it would
// stand on a creek (CreekClearance). Our starts that stay are remembered for StructureClearance (trees, when the start chunk is out of reach).
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {

    @WrapOperation(method = "method_41041", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/chunk/ChunkGenerator;trySetStructureStart(Lnet/minecraft/structure/StructureSet$WeightedEntry;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/registry/DynamicRegistryManager;Lnet/minecraft/world/gen/noise/NoiseConfig;Lnet/minecraft/structure/StructureTemplateManager;JLnet/minecraft/world/chunk/Chunk;Lnet/minecraft/util/math/ChunkPos;Lnet/minecraft/util/math/ChunkSectionPos;Lnet/minecraft/registry/RegistryKey;)Z"))
    private boolean structuresexpanded$spaced(ChunkGenerator generator, StructureSet.WeightedEntry entry, StructureAccessor accessor, DynamicRegistryManager registries,
                                              NoiseConfig noise, StructureTemplateManager templates, long seed, Chunk chunk, ChunkPos pos, ChunkSectionPos section,
                                              RegistryKey<World> world, Operation<Boolean> original, @Local(argsOnly = true) RegistryEntry<StructureSet> set,
                                              @Local(argsOnly = true) StructurePlacementCalculator calculator) {
        if (SameTypeSpacing.tooClose(generator, set.value(), entry.structure(), calculator, noise, chunk, pos)) {
            return false;
        }
        return original.call(generator, entry, accessor, registries, noise, templates, seed, chunk, pos, section, world);
    }

    @WrapOperation(method = "trySetStructureStart", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/structure/Structure;createStructureStart(Lnet/minecraft/registry/entry/RegistryEntry;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/registry/DynamicRegistryManager;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Lnet/minecraft/world/biome/source/BiomeSource;Lnet/minecraft/world/gen/noise/NoiseConfig;Lnet/minecraft/structure/StructureTemplateManager;JLnet/minecraft/util/math/ChunkPos;ILnet/minecraft/world/HeightLimitView;Ljava/util/function/Predicate;)Lnet/minecraft/structure/StructureStart;"))
    private StructureStart structuresexpanded$offCreeks(Structure structure, RegistryEntry<Structure> entry, RegistryKey<World> world, DynamicRegistryManager registries,
                                                      ChunkGenerator generator, BiomeSource biomes, NoiseConfig noise, StructureTemplateManager templates, long seed,
                                                      ChunkPos pos, int references, HeightLimitView height, Predicate<RegistryEntry<Biome>> valid, Operation<StructureStart> original) {
        StructureStart start = original.call(structure, entry, world, registries, generator, biomes, noise, templates, seed, pos, references, height, valid);
        boolean ours = entry.getKey().map(key -> key.getValue().getNamespace().equals(Structuresexpanded.MOD_ID)).orElse(false);
        if (start.hasChildren() && world == World.OVERWORLD && ours && CreekClearance.onCreek(start, noise)) {
            return StructureStart.DEFAULT;
        }
        if (ours) {
            StructureClearance.remember(structure, pos, start); // trees far from the start chunk see its pieces
        }
        return start;
    }

    // What our sets' spots in the chunk got, for locator books and the structure map (KnownSpots).
    @Inject(method = "setStructureStarts", at = @At("TAIL"))
    private void structuresexpanded$knownSpots(DynamicRegistryManager registryManager, StructurePlacementCalculator calculator, StructureAccessor structureAccessor,
            Chunk chunk, StructureTemplateManager templateManager, RegistryKey<World> dimension, CallbackInfo ci) {
        KnownSpots.generated(dimension, calculator, chunk);
    }
}
