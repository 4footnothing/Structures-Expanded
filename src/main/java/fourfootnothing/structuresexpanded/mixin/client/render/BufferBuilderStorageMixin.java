package fourfootnothing.structuresexpanded.mixin.client.render;

import fourfootnothing.structuresexpanded.client.render.CopperGlint;
import net.minecraft.client.render.BufferBuilderStorage;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.BufferAllocator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.SequencedMap;

// Give the copper item glint layers their own buffers (like vanilla's glint), so they can be drawn at the same time as the item.
@Mixin(BufferBuilderStorage.class)
public class BufferBuilderStorageMixin {

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/VertexConsumerProvider;immediate(Ljava/util/SequencedMap;Lnet/minecraft/client/util/BufferAllocator;)Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;", ordinal = 0), index = 0)
    private SequencedMap<RenderLayer, BufferAllocator> structuresexpanded$reserveCopperGlint(SequencedMap<RenderLayer, BufferAllocator> layers) {
        for (RenderLayer layer : CopperGlint.ITEM_LAYERS) {
            layers.putIfAbsent(layer, new BufferAllocator(layer.getExpectedBufferSize()));
        }
        return layers;
    }
}
