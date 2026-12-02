package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.ModBiomes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.surfacebuilder.MaterialRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

// Surface rules naming a biome (the overworld's noise settings: the mangrove swamp's mud, the swamp's puddles) name its Lush Tops copy
// too, so the copies' ground looks like their parent's.
@Mixin(MaterialRules.class)
public class MaterialRulesMixin {

    @ModifyVariable(method = "biome(Ljava/util/List;)Lnet/minecraft/world/gen/surfacebuilder/MaterialRules$BiomeMaterialCondition;", at = @At("HEAD"), argsOnly = true)
    private static List<RegistryKey<Biome>> structuresexpanded$lushTops(List<RegistryKey<Biome>> biomes) {
        List<RegistryKey<Biome>> copies = biomes.stream().map(ModBiomes.LUSH_TOPS::get).filter(Objects::nonNull).filter(copy -> !biomes.contains(copy)).toList();
        return copies.isEmpty() ? biomes : Stream.concat(biomes.stream(), copies.stream()).toList();
    }
}
