package fourfootnothing.structuresexpanded.mixin.world;

import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryOwner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// The registry an entry belongs to (MultiNoiseBiomeSourceMixin: our biomes' entries from a biome source's own registry).
@Mixin(RegistryEntry.Reference.class)
public interface RegistryEntryReferenceAccessor<T> {

    @Accessor("owner")
    RegistryEntryOwner<T> structuresexpanded$getOwner();
}
