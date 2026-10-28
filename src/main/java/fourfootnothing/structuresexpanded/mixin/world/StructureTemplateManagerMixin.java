package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.settings.TemplateIdHolder;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.Optional;

// Tags each loaded structure template with its file id, so we know which ones are ours.
@Mixin(StructureTemplateManager.class)
public class StructureTemplateManagerMixin {

    // Templates moved into folders (Oct 20) and the large airship renamed trading_airship (Oct 25): structures saved before still ask for the old ids.
    private static final Map<Identifier, Identifier> MOVED = Map.of(
            Structuresexpanded.id("airship_large_1_back"), Structuresexpanded.id("trading_airship/trading_airship_back"),
            Structuresexpanded.id("airship_large_1_front"), Structuresexpanded.id("trading_airship/trading_airship_front"),
            Structuresexpanded.id("airship_large_1/airship_large_1_back"), Structuresexpanded.id("trading_airship/trading_airship_back"),
            Structuresexpanded.id("airship_large_1/airship_large_1_front"), Structuresexpanded.id("trading_airship/trading_airship_front"),
            Structuresexpanded.id("copper_temple_bottom"), Structuresexpanded.id("copper_temple/copper_temple_bottom"),
            Structuresexpanded.id("copper_temple_top"), Structuresexpanded.id("copper_temple/copper_temple_top"));

    @ModifyVariable(method = "getTemplate", at = @At("HEAD"), argsOnly = true)
    private Identifier structuresexpanded$movedTemplates(Identifier id) {
        return MOVED.getOrDefault(id, id);
    }

    @Inject(method = "getTemplate", at = @At("RETURN"))
    private void structuresexpanded$rememberId(Identifier id, CallbackInfoReturnable<Optional<StructureTemplate>> cir) {
        cir.getReturnValue().ifPresent(template -> ((TemplateIdHolder) template).structuresexpanded$setId(id));
    }
}
