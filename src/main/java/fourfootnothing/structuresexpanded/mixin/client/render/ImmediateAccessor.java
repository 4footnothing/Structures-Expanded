package fourfootnothing.structuresexpanded.mixin.client.render;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.SequencedMap;

// Which layers a vertex consumer provider has its own buffer for.
@Mixin(VertexConsumerProvider.Immediate.class)
public interface ImmediateAccessor {
    @Accessor("layerBuffers")
    SequencedMap<RenderLayer, BufferAllocator> structuresexpanded$getLayerBuffers();
}
