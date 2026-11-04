package fourfootnothing.structuresexpanded.client.render;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.ZombieEntityRenderer;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.ZombieEntityModel;
import net.minecraft.client.render.entity.state.ZombieEntityRenderState;
import net.minecraft.util.Identifier;

// Miner zombies: the miner texture (its head band on the hat layer, so it stands out from the zombie head under it) and a headlamp
// drawn full bright on top in torch flame yellow (miner_zombie_glow). The lamp is shared with TntMinerZombieRenderer.
public class MinerZombieRenderer extends ZombieEntityRenderer {

    private static final Identifier TEXTURE = Structuresexpanded.id("textures/entity/miner_zombie.png");

    public MinerZombieRenderer(EntityRendererFactory.Context context) {
        super(context);
        addFeature(lamp(this, "miner_zombie_glow"));
    }

    @Override
    public Identifier getTexture(ZombieEntityRenderState state) {
        return TEXTURE;
    }

    static <S extends ZombieEntityRenderState> EyesFeatureRenderer<S, ZombieEntityModel<S>> lamp(FeatureRendererContext<S, ZombieEntityModel<S>> context, String glow) {
        RenderLayer layer = RenderLayer.getEyes(Structuresexpanded.id("textures/entity/" + glow + ".png"));
        return new EyesFeatureRenderer<>(context) {
            @Override
            public RenderLayer getEyesTexture() {
                return layer;
            }
        };
    }
}
