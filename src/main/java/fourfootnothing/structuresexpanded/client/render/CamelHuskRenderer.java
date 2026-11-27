package fourfootnothing.structuresexpanded.client.render;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.CamelEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.CamelSaddleEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.state.CamelEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

// The camel husk (backport/CamelHuskEntity): the camel's model and animations with its own texture and saddle (1.21.8 has no camel husk
// saddle equipment layer, so the saddle is drawn here with its texture).
public class CamelHuskRenderer extends CamelEntityRenderer {

    private static final Identifier TEXTURE = Identifier.ofVanilla("textures/entity/camel/camel_husk.png");
    private static final Identifier SADDLE = Identifier.ofVanilla("textures/entity/equipment/camel_husk_saddle/saddle.png");

    public CamelHuskRenderer(EntityRendererFactory.Context context) {
        super(context);
        features.clear(); // the camel's saddle layer
        CamelSaddleEntityModel saddle = new CamelSaddleEntityModel(context.getPart(EntityModelLayers.CAMEL_SADDLE));
        addFeature(new FeatureRenderer<>(this) {
            @Override
            public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, CamelEntityRenderState state, float limbAngle, float limbDistance) {
                if (!state.saddleStack.isEmpty()) {
                    saddle.setAngles(state);
                    saddle.render(matrices, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(SADDLE)), light, OverlayTexture.DEFAULT_UV);
                }
            }
        });
    }

    @Override
    public Identifier getTexture(CamelEntityRenderState state) {
        return TEXTURE;
    }
}
