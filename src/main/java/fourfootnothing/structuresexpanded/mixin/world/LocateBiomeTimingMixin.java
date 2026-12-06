package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.datafixers.util.Pair;
import fourfootnothing.structuresexpanded.command.DebugCommand;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.Predicate;

@Mixin(ServerWorld.class)
public abstract class LocateBiomeTimingMixin {

    // Debug mode: every biome search (/locate biome) and how long it took.
    @WrapMethod(method = "locateBiome")
    private Pair<BlockPos, RegistryEntry<Biome>> structuresexpanded$time(Predicate<RegistryEntry<Biome>> predicate, BlockPos pos, int radius, int horizontalStep,
                                                                         int verticalStep, Operation<Pair<BlockPos, RegistryEntry<Biome>>> original) {
        if (!DebugCommand.isOn()) {
            return original.call(predicate, pos, radius, horizontalStep, verticalStep);
        }
        long started = System.currentTimeMillis();
        Pair<BlockPos, RegistryEntry<Biome>> found = original.call(predicate, pos, radius, horizontalStep, verticalStep);
        DebugCommand.reportToOps(((ServerWorld) (Object) this).getServer(), "Biome search (" + (found == null ? "none found" : DebugCommand.name(found.getSecond())) + ")",
                System.currentTimeMillis() - started);
        return found;
    }
}
