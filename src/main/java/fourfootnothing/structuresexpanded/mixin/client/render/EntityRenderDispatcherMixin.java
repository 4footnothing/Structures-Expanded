package fourfootnothing.structuresexpanded.mixin.client.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Deflection: the totem that pops up in front of you (display named after your UUID, AlexnosederTotemShield)
// isn't drawn in your own first-person view, so it doesn't block it. Everyone else, and third person, still sees it.
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void structuresexpanded$hideOwnDeflection(E entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (!(entity instanceof DisplayEntity)) {
            return;
        }
        Text name = entity.getCustomName();
        MinecraftClient client = MinecraftClient.getInstance();
        Entity camera = client.getCameraEntity();
        if (name != null && camera != null && client.options.getPerspective().isFirstPerson() && name.getString().equals(camera.getUuidAsString())) {
            cir.setReturnValue(false);
        }
    }
}
