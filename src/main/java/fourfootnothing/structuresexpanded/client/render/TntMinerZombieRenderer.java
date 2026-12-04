package fourfootnothing.structuresexpanded.client.render;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.underground.TntMinerZombieEntity;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.TntMinecartEntityRenderer;
import net.minecraft.client.render.entity.ZombieBaseEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.ZombieEntityModel;
import net.minecraft.client.render.entity.state.ZombieEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

// TNT miner zombies: the miner texture with a red shirt, a strap across it, soot and a redstone headlamp (tnt_miner_zombie, glow in tnt_miner_zombie_glow) and a half-size TNT
// block strapped to its back, flashing white once lit (like primed TNT).
public class TntMinerZombieRenderer extends ZombieBaseEntityRenderer<TntMinerZombieEntity, TntMinerZombieRenderer.State, ZombieEntityModel<TntMinerZombieRenderer.State>> {

    private static final Identifier TEXTURE = Structuresexpanded.id("textures/entity/tnt_miner_zombie.png");

    public static class State extends ZombieEntityRenderState {
        boolean lit;
    }

    public TntMinerZombieRenderer(EntityRendererFactory.Context context) {
        super(context, new ZombieEntityModel<>(context.getPart(EntityModelLayers.ZOMBIE)), new ZombieEntityModel<>(context.getPart(EntityModelLayers.ZOMBIE_BABY)),
                new ZombieEntityModel<>(context.getPart(EntityModelLayers.ZOMBIE_INNER_ARMOR)), new ZombieEntityModel<>(context.getPart(EntityModelLayers.ZOMBIE_OUTER_ARMOR)),
                new ZombieEntityModel<>(context.getPart(EntityModelLayers.ZOMBIE_BABY_INNER_ARMOR)), new ZombieEntityModel<>(context.getPart(EntityModelLayers.ZOMBIE_BABY_OUTER_ARMOR)));
        addFeature(MinerZombieRenderer.lamp(this, "tnt_miner_zombie_glow"));
        BlockRenderManager blocks = context.getBlockRenderManager();
        addFeature(new FeatureRenderer<State, ZombieEntityModel<State>>(this) {
            @Override
            public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, State state, float limbAngle, float limbDistance) {
                if (state.invisible) {
                    return;
                }
                matrices.push();
                getContextModel().body.applyTransform(matrices);
                matrices.translate(4 / 16.0F, 9 / 16.0F, 2 / 16.0F); // model space is upside down: from this corner the block spans x -4..4, y 1..9, z 2..10 px
                matrices.scale(-0.5F, -0.5F, 0.5F);
                TntMinecartEntityRenderer.renderFlashingBlock(blocks, Blocks.TNT.getDefaultState(), matrices, vertexConsumers, light, state.lit && (int) (state.age / 4) % 2 == 0);
                matrices.pop();
            }
        });
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void updateRenderState(TntMinerZombieEntity zombie, State state, float tickDelta) {
        super.updateRenderState(zombie, state, tickDelta);
        state.lit = zombie.isLit();
    }

    @Override
    public Identifier getTexture(State state) {
        return TEXTURE;
    }
}
