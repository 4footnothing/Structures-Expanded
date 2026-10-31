package fourfootnothing.structuresexpanded.client.screen;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

// All of a circular tab's line rectangles drawn as one GUI element. The game compares each new element with the ones before it, so
// thousands of separate rectangles (every step of a slanted line) got very slow once zooming out brought them all on screen.
public final class AdvancementLines {

    private static final IntArrayList RECTANGLES = new IntArrayList();

    public static void add(int x0, int y0, int x1, int y1) {
        RECTANGLES.add(x0);
        RECTANGLES.add(y0);
        RECTANGLES.add(x1);
        RECTANGLES.add(y1);
    }

    public static void draw(DrawContext context, int colour) {
        ScreenRect page = context.scissorStack.peekLast();
        context.state.addSimpleElement(new Lines(new Matrix3x2f(context.getMatrices()), RECTANGLES.toIntArray(), colour, page));
        RECTANGLES.clear();
    }

    private record Lines(Matrix3x2f pose, int[] rectangles, int colour, ScreenRect scissorArea) implements SimpleGuiElementRenderState {

        @Override
        public void setupVertices(VertexConsumer vertices, float depth) {
            for (int i = 0; i < rectangles.length; i += 4) {
                int x0 = rectangles[i], y0 = rectangles[i + 1], x1 = rectangles[i + 2], y1 = rectangles[i + 3];
                vertices.vertex(pose, x0, y0, depth).color(colour);
                vertices.vertex(pose, x0, y1, depth).color(colour);
                vertices.vertex(pose, x1, y1, depth).color(colour);
                vertices.vertex(pose, x1, y0, depth).color(colour);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Override
        public ScreenRect bounds() {
            return scissorArea;
        }
    }
}
