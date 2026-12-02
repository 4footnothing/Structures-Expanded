package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.world.ModBiomes;
import net.minecraft.registry.RegistryEntryLookup;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.MultiNoiseBiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.stream.Stream;

// Our biomes laid over vanilla's biome picks (ModBiomes), in any biome source that has forest (the overworld's).
// The source must also list them as its own, or their features never generate.
@Mixin(MultiNoiseBiomeSource.class)
public abstract class MultiNoiseBiomeSourceMixin {

    @Unique
    private ModBiomes.Entries structuresexpanded$ours;

    @Shadow
    protected abstract MultiNoiseUtil.Entries<RegistryEntry<Biome>> getBiomeEntries();

    // Our entries come from the registry the source's own forest entry belongs to (the registries are complete by the first call).
    @Unique
    @SuppressWarnings("unchecked")
    private ModBiomes.Entries structuresexpanded$ours() {
        if (structuresexpanded$ours == null) {
            ModBiomes.Entries ours = ModBiomes.Entries.NONE;
            for (var entry : getBiomeEntries().getEntries()) {
                if (entry.getSecond().matchesKey(BiomeKeys.FOREST) && entry.getSecond() instanceof RegistryEntry.Reference<Biome> forest
                        && ((RegistryEntryReferenceAccessor<Biome>) forest).structuresexpanded$getOwner() instanceof RegistryEntryLookup<?> biomes) {
                    ours = new ModBiomes.Entries((RegistryEntryLookup<Biome>) biomes);
                    break;
                }
            }
            structuresexpanded$ours = ours;
        }
        return structuresexpanded$ours;
    }

    @ModifyReturnValue(method = "getBiome", at = @At("RETURN"))
    private RegistryEntry<Biome> structuresexpanded$ownBiomes(RegistryEntry<Biome> biome, int x, int y, int z, MultiNoiseUtil.MultiNoiseSampler noise) {
        return ModBiomes.replace(biome, x, y, z, noise, structuresexpanded$ours(), point -> getBiomeEntries().get(point));
    }

    @ModifyReturnValue(method = "biomeStream", at = @At("RETURN"))
    private Stream<RegistryEntry<Biome>> structuresexpanded$listOwnBiomes(Stream<RegistryEntry<Biome>> biomes) {
        return Stream.concat(biomes, structuresexpanded$ours().stream());
    }
}
