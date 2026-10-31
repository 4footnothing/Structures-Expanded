package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import fourfootnothing.structuresexpanded.command.DebugCommand;
import fourfootnothing.structuresexpanded.command.DebugOverlay;
import net.minecraft.util.collection.BoundedRegionArray;
import net.minecraft.world.chunk.AbstractChunkHolder;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkGenerationContext;
import net.minecraft.world.chunk.ChunkGenerationStep;
import net.minecraft.world.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.concurrent.CompletableFuture;

@Mixin(ChunkGenerationStep.class)
public abstract class ChunkGenerationStepMixin {

    @Shadow
    @Final
    ChunkStatus targetStatus;

    // Debug mode: how long a chunk takes to generate. A chunk that already got this far is only being loaded.
    @WrapMethod(method = "run")
    private CompletableFuture<Chunk> structuresexpanded$timeStep(ChunkGenerationContext context, BoundedRegionArray<AbstractChunkHolder> chunks, Chunk chunk, Operation<CompletableFuture<Chunk>> original) {
        if (!DebugCommand.isOn() || chunk.getStatus().isAtLeast(targetStatus)) {
            return original.call(context, chunks, chunk);
        }
        long started = System.nanoTime();
        CompletableFuture<Chunk> done = original.call(context, chunks, chunk);
        done.thenRun(() -> DebugOverlay.step(chunk.getPos(), System.nanoTime() - started, targetStatus == ChunkStatus.FULL));
        return done;
    }
}
