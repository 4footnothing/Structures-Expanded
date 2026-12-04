package fourfootnothing.structuresexpanded.client.render;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.ZombieEntityRenderer;
import net.minecraft.client.render.entity.state.ZombieEntityRenderState;
import net.minecraft.util.Identifier;

// Mineshaft zombies (MiningMobs): a zombie in raw gold and gold ingot colours (claude-notes/gen_textures_dec4.js), eyes glowing gold.
public class MineshaftZombieRenderer extends ZombieEntityRenderer {

    private static final Identifier TEXTURE = Structuresexpanded.id("textures/entity/mineshaft_zombie.png");

    public MineshaftZombieRenderer(EntityRendererFactory.Context context) {
        super(context);
        addFeature(MinerZombieRenderer.lamp(this, "mineshaft_zombie_eyes"));
    }

    @Override
    public Identifier getTexture(ZombieEntityRenderState state) {
        return TEXTURE;
    }
}
