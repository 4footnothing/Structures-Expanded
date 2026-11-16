package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.MountainClearance;
import fourfootnothing.structuresexpanded.world.VanillaStructureGap;
import net.minecraft.world.gen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(Structure.class)
public abstract class StructureMixin {

    // Our structures give way to vanilla ones (VanillaStructureGap) and our flying ones to our mountains (MountainClearance): worldgen, /locate and the map all ask here.
    @Inject(method = "getValidStructurePosition", at = @At("RETURN"), cancellable = true)
    private void structuresexpanded$keepClearOfVanilla(Structure.Context context, CallbackInfoReturnable<Optional<Structure.StructurePosition>> cir) {
        Optional<Structure.StructurePosition> position = cir.getReturnValue();
        if (position.isPresent() && VanillaStructureGap.isOurs((Structure) (Object) this, context)
                && (MountainClearance.blocked((Structure) (Object) this, context, position.get().position()) || VanillaStructureGap.clashes(context, position.get().position()))) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
