package fourfootnothing.structuresexpanded.client.render;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.ZombieEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.ZombieEntityModel;
import net.minecraft.client.render.entity.state.ZombieEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;

// Miner zombies: the miner texture (its head band on the hat layer, so it stands out from the zombie head under it) and a headlamp
// drawn full bright on top in torch flame yellow (miner_zombie_glow), flickering between 80 and 100%.
public class MinerZombieRenderer extends ZombieEntityRenderer {

    private static final Identifier TEXTURE = Structuresexpanded.id("textures/entity/miner_zombie.png");
    private static final RenderLayer LAMP = RenderLayer.getEyes(Structuresexpanded.id("textures/entity/miner_zombie_glow.png"));

    public MinerZombieRenderer(EntityRendererFactory.Context context) {
        super(context);
        addFeature(new FeatureRenderer<ZombieEntityRenderState, ZombieEntityModel<ZombieEntityRenderState>>(this) {
            @Override
            public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, ZombieEntityRenderState state, float limbAngle, float limbDistance) {
                if (!state.invisible) {
                    float flicker = 0.9F + 0.1F * MathHelper.sin(state.age * 0.7F) * MathHelper.sin(state.age * 0.23F + 1.0F);
                    getContextModel().render(matrices, vertexConsumers.getBuffer(LAMP), LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV,
                            ColorHelper.fromFloats(1.0F, flicker, flicker, flicker));
                }
            }
        });
    }

    @Override
    public Identifier getTexture(ZombieEntityRenderState state) {
        return TEXTURE;
    }
}
