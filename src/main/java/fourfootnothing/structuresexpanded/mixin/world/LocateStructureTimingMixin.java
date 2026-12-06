package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.datafixers.util.Pair;
import fourfootnothing.structuresexpanded.command.DebugCommand;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ChunkGenerator.class)
public abstract class LocateStructureTimingMixin {

    // Debug mode: every structure search the game runs (/locate, eyes of ender, explorer maps, dolphins) and how long it took.
    @WrapMethod(method = "locateStructure(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/registry/entry/RegistryEntryList;Lnet/minecraft/util/math/BlockPos;IZ)Lcom/mojang/datafixers/util/Pair;")
    private Pair<BlockPos, RegistryEntry<Structure>> structuresexpanded$time(ServerWorld world, RegistryEntryList<Structure> structures, BlockPos center, int radius,
                                                                             boolean skipReferenced, Operation<Pair<BlockPos, RegistryEntry<Structure>>> original) {
        if (!DebugCommand.isOn()) {
            return original.call(world, structures, center, radius, skipReferenced);
        }
        long started = System.currentTimeMillis();
        Pair<BlockPos, RegistryEntry<Structure>> found = original.call(world, structures, center, radius, skipReferenced);
        DebugCommand.reportToOps(world.getServer(), "Structure search (" + DebugCommand.names(structures) + (found == null ? ", none found" : "") + ")",
                System.currentTimeMillis() - started);
        return found;
    }
}
