package fourfootnothing.structuresexpanded.client.render;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.HuskEntityRenderer;
import net.minecraft.client.render.entity.state.ZombieEntityRenderState;
import net.minecraft.util.Identifier;

// Red husks (underground/RedHusks): the husk's model with its texture turned to red sand tones (claude-notes/gen_red_husk_nov24.js).
public class RedHuskRenderer extends HuskEntityRenderer {

    private static final Identifier TEXTURE = Structuresexpanded.id("textures/entity/red_husk.png");

    public RedHuskRenderer(EntityRendererFactory.Context context) {
        super(context);
    }

    @Override
    public Identifier getTexture(ZombieEntityRenderState state) {
        return TEXTURE;
    }
}
