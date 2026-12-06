package fourfootnothing.structuresexpanded.client.render;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.feature.HeadFeatureRenderer;
import net.minecraft.client.render.entity.model.SlimeEntityModel;
import net.minecraft.client.render.entity.state.SlimeEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

// Slimes don't draw a head item: whatever they wear (the Slime King's crown, SlimeCrown) sits on their cube as on a player's head
// (the cube is 8 pixels, like a head; its bottom at y 24/16 in model space stands in for the neck).
public class SlimeCrownFeature extends FeatureRenderer<SlimeEntityRenderState, SlimeEntityModel> {

    private static final float KING_LIFT = 2 / 16F;

    public SlimeCrownFeature(FeatureRendererContext<SlimeEntityRenderState, SlimeEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, SlimeEntityRenderState state, float limbAngle, float limbDistance) {
        if (state.headItemRenderState.isEmpty()) {
            return;
        }
        matrices.push();
        matrices.translate(0, state.size <= 1 ? 1.5F - KING_LIFT : 1.5F, 0); // the true king's (small) crown sits 2 pixels higher than a head's
        HeadFeatureRenderer.translate(matrices, HeadFeatureRenderer.HeadTransformation.DEFAULT);
        state.headItemRenderState.render(matrices, vertexConsumers, light, OverlayTexture.DEFAULT_UV);
        matrices.pop();
    }
}
