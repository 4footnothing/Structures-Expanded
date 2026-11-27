package fourfootnothing.structuresexpanded.client.render;

import fourfootnothing.structuresexpanded.backport.ParchedEntity;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.AbstractSkeletonEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.state.SkeletonEntityRenderState;
import net.minecraft.util.Identifier;

// The parched (backport/ParchedEntity): vanilla 1.21.11's skeleton model with a second, thicker body layer (64x64 texture).
public class ParchedRenderer extends AbstractSkeletonEntityRenderer<ParchedEntity, SkeletonEntityRenderState> {

    public static final EntityModelLayer LAYER = new EntityModelLayer(Identifier.ofVanilla("parched"), "main");
    private static final Identifier TEXTURE = Identifier.ofVanilla("textures/entity/skeleton/parched.png");

    public ParchedRenderer(EntityRendererFactory.Context context) {
        super(context, LAYER, EntityModelLayers.SKELETON_INNER_ARMOR, EntityModelLayers.SKELETON_OUTER_ARMOR);
    }

    @Override
    public Identifier getTexture(SkeletonEntityRenderState state) {
        return TEXTURE;
    }

    @Override
    public SkeletonEntityRenderState createRenderState() {
        return new SkeletonEntityRenderState();
    }

    // SkeletonModel.createSingleModelDualBodyLayer (1.21.11).
    public static TexturedModelData texturedModelData() {
        ModelData data = BipedEntityModel.getModelData(Dilation.NONE, 0);
        ModelPartData root = data.getRoot();
        root.addChild("body", ModelPartBuilder.create().uv(16, 16).cuboid(-4, 0, -2, 8, 12, 4).uv(28, 0).cuboid(-4, 10, -2, 8, 1, 4)
                .uv(16, 48).cuboid(-4, 0, -2, 8, 12, 4, new Dilation(0.025F)), ModelTransform.NONE);
        root.addChild("head", ModelPartBuilder.create().uv(0, 0).cuboid(-4, -8, -4, 8, 8, 8).uv(0, 32).cuboid(-4, -8, -4, 8, 8, 8, new Dilation(0.2F)),
                ModelTransform.NONE).addChild("hat", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("right_arm", ModelPartBuilder.create().uv(40, 16).cuboid(-1, -2, -1, 2, 12, 2).uv(42, 33).cuboid(-1.55F, -2.025F, -1.5F, 3, 12, 3),
                ModelTransform.origin(-5.5F, 2, 0));
        root.addChild("left_arm", ModelPartBuilder.create().uv(56, 16).cuboid(-1, -2, -1, 2, 12, 2).uv(40, 48).cuboid(-1.45F, -2.025F, -1.5F, 3, 12, 3),
                ModelTransform.origin(5.5F, 2, 0));
        root.addChild("right_leg", ModelPartBuilder.create().uv(0, 16).cuboid(-1, 0, -1, 2, 12, 2).uv(0, 49).cuboid(-1.5F, 0, -1.5F, 3, 12, 3),
                ModelTransform.origin(-2, 12, 0));
        root.addChild("left_leg", ModelPartBuilder.create().uv(0, 16).cuboid(-1, 0, -1, 2, 12, 2).uv(4, 49).cuboid(-1.5F, 0, -1.5F, 3, 12, 3),
                ModelTransform.origin(2, 12, 0));
        return TexturedModelData.of(data, 64, 64);
    }
}
