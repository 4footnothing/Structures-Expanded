package fourfootnothing.structuresexpanded.client.render;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.SkeletonEntityRenderer;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.model.SkeletonEntityModel;
import net.minecraft.client.render.entity.state.SkeletonEntityRenderState;
import net.minecraft.util.Identifier;

// Mineshaft skeletons (MiningMobs): bones in gold ingot colours (claude-notes/gen_textures_dec4.js), eyes glowing gold.
public class MineshaftSkeletonRenderer extends SkeletonEntityRenderer {

    private static final Identifier TEXTURE = Structuresexpanded.id("textures/entity/mineshaft_skeleton.png");
    private static final RenderLayer EYES = RenderLayer.getEyes(Structuresexpanded.id("textures/entity/mineshaft_skeleton_eyes.png"));

    public MineshaftSkeletonRenderer(EntityRendererFactory.Context context) {
        super(context);
        addFeature(new EyesFeatureRenderer<SkeletonEntityRenderState, SkeletonEntityModel<SkeletonEntityRenderState>>(this) {
            @Override
            public RenderLayer getEyesTexture() {
                return EYES;
            }
        });
    }

    @Override
    public Identifier getTexture(SkeletonEntityRenderState state) {
        return TEXTURE;
    }
}
