package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.boss.StructureRebuild;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.pool.SinglePoolElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A summoned boss's structure rebuild: no entities, containers kept as they are (StructureRebuild).
@Mixin(SinglePoolElement.class)
public abstract class SinglePoolElementMixin {

    @ModifyReturnValue(method = "createPlacementData", at = @At("RETURN"))
    private StructurePlacementData structuresexpanded$rebuild(StructurePlacementData data) {
        return StructureRebuild.adjust(data);
    }
}
