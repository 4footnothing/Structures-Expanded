package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Pair;
import fourfootnothing.structuresexpanded.world.ModBiomes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

@Mixin(StructurePlacementCalculator.class)
public class StructurePlacementCalculatorMixin {

    private static final int RADIUS = 4000, STEP = 32, SURFACE_Y = 64; // blocks, biome cells (128 blocks: 32 took ~29 s of every world load), sea-level biome not the caves under it

    // Concentric rings (strongholds) move each slot to a preferred biome within 112 blocks. Our ring structures (Copper Temple, ice spire:
    // preferred_biomes is one of our tags) need rare biomes, so theirs looks up to RADIUS away and takes a random spot of it (mostly well inside
    // the biome; the nearest would be its edge). FlatLandStructure's search_radius then finds flat ground near it.
    @WrapOperation(method = "method_46698", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/source/BiomeSource;locateBiome(IIIILjava/util/function/Predicate;Lnet/minecraft/util/math/random/Random;Lnet/minecraft/world/biome/source/util/MultiNoiseUtil$MultiNoiseSampler;)Lcom/mojang/datafixers/util/Pair;"))
    private Pair<BlockPos, RegistryEntry<Biome>> structuresexpanded$searchWider(BiomeSource source, int x, int y, int z, int radius, Predicate<RegistryEntry<Biome>> predicate,
                                                                              Random random, MultiNoiseUtil.MultiNoiseSampler sampler, Operation<Pair<BlockPos, RegistryEntry<Biome>>> original,
                                                                              @Local(argsOnly = true) RegistryEntryList<Biome> biomes) {
        if (biomes.getTagKey().filter(tag -> tag.id().getNamespace().equals("structuresexpanded")).isPresent()) {
            ModBiomes.NO_CREEKS.set(true); // their tags have no creek
            try {
                return source.locateBiome(x, SURFACE_Y, z, RADIUS, STEP, predicate, random, false, sampler);
            } finally {
                ModBiomes.NO_CREEKS.set(false);
            }
        }
        return original.call(source, x, y, z, radius, predicate, random, sampler);
    }
}
