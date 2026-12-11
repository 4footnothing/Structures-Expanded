package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.structure.LushSurroundingsPiece;
import net.minecraft.structure.StructurePiece;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.gen.StructureWeightSampler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StructureWeightSampler.class)
public class StructureWeightSamplerMixin {

    // The lush ring isn't blended into the terrain: vanilla took its box's bottom (14 under the house) as ground and dug a hole there.
    @WrapOperation(method = "method_42694", at = @At(value = "INVOKE", target = "Lnet/minecraft/structure/StructurePiece;intersectsChunk(Lnet/minecraft/util/math/ChunkPos;I)Z"))
    private static boolean structuresexpanded$skipLushRing(StructurePiece piece, ChunkPos pos, int margin, Operation<Boolean> original) {
        return !(piece instanceof LushSurroundingsPiece) && original.call(piece, pos, margin);
    }
}
