package fourfootnothing.structuresexpanded.mixin.world;

import net.minecraft.structure.PoolStructurePiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

// Where the terrain blends to around a jigsaw piece (FlatLandStructure ground_layer).
@Mixin(PoolStructurePiece.class)
public interface PoolStructurePieceAccessor {
    @Mutable
    @Accessor("groundLevelDelta")
    void structuresexpanded$setGroundLevelDelta(int delta);
}
