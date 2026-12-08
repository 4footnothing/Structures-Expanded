package fourfootnothing.structuresexpanded.client.screen;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;
import java.util.stream.Stream;

// The Structures Expanded tab's background (AdvancementTabMixin): stone at the top, then andesite, cobblestone, mossy cobblestone, tuff and deepslate at
// the bottom, the gradient laid over the tree itself, centred on the root icon; stone carries on above it, deepslate below. Its 16 px tiles sit
// on the tree's own grid and scale with it, so panning and zooming move the whole picture and no tile changes its stone. Band edges wave across the columns and are speckled per tile, so they blend unevenly instead of in lines.
public final class AdvancementBackground {

    private static final List<Identifier> BANDS = Stream.of("stone", "andesite", "cobblestone", "mossy_cobblestone", "tuff", "deepslate")
            .map(block -> Identifier.ofVanilla("textures/block/" + block + ".png")).toList();
    // col / row: the tile's place in the scrolling grid (its wave and speckle); depth: where it lies in the gradient, 0 at the top, 1 at the bottom.
    private static Identifier tile(int col, int row, double depth) {
        double wave = 0.06 * Math.sin(col * 0.45) + 0.04 * Math.sin(col * 1.3 + 2);
        double speckle = (noise(col, row) - 0.5) * 0.2;
        return BANDS.get(MathHelper.clamp((int) Math.floor((depth + wave + speckle) * BANDS.size()), 0, BANDS.size() - 1));
    }

    // Every tile on the page, one GUI element per stone (zoomed out there are thousands); corners rounded to whole pixels so tiles never overlap.
    // originX / Y: the tree's origin in page pixels / zoom; depth: a tree y to its place in the gradient.
    public static void draw(DrawContext context, double originX, double originY, float zoom, int width, int height, DoubleUnaryOperator depth) {
        Map<Identifier, IntArrayList> quads = new LinkedHashMap<>();
        int col0 = MathHelper.floor(-originX / 16), col1 = MathHelper.ceil((width / zoom - originX) / 16);
        int row0 = MathHelper.floor(-originY / 16), row1 = MathHelper.ceil((height / zoom - originY) / 16);
        for (int row = row0; row < row1; row++) {
            double tileDepth = depth.applyAsDouble(row * 16 + 8);
            int y0 = (int) Math.round((originY + row * 16) * zoom), y1 = (int) Math.round((originY + row * 16 + 16) * zoom);
            for (int col = col0; col < col1; col++) {
                int x0 = (int) Math.round((originX + col * 16) * zoom), x1 = (int) Math.round((originX + col * 16 + 16) * zoom);
                IntArrayList list = quads.computeIfAbsent(tile(col, row, tileDepth), id -> new IntArrayList());
                list.add(x0);
                list.add(y0);
                list.add(x1);
                list.add(y1);
            }
        }
        ScreenRect page = context.scissorStack.peekLast();
        quads.forEach((texture, list) -> context.state.addSimpleElement(new Tiles(new Matrix3x2f(context.getMatrices()), list.toIntArray(),
                TextureSetup.withoutGlTexture(MinecraftClient.getInstance().getTextureManager().getTexture(texture).getGlTextureView()), page)));
    }

    private record Tiles(Matrix3x2f pose, int[] quads, TextureSetup textureSetup, ScreenRect scissorArea) implements SimpleGuiElementRenderState {

        @Override
        public void setupVertices(VertexConsumer vertices, float depth) {
            for (int i = 0; i < quads.length; i += 4) {
                int x0 = quads[i], y0 = quads[i + 1], x1 = quads[i + 2], y1 = quads[i + 3];
                vertices.vertex(pose, x0, y0, depth).texture(0, 0).color(-1);
                vertices.vertex(pose, x0, y1, depth).texture(0, 1).color(-1);
                vertices.vertex(pose, x1, y1, depth).texture(1, 1).color(-1);
                vertices.vertex(pose, x1, y0, depth).texture(1, 0).color(-1);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI_TEXTURED;
        }

        @Override
        public ScreenRect bounds() {
            return scissorArea;
        }
    }

    private static double noise(int x, int y) {
        long hash = x * 73856093L ^ y * 19349663L;
        hash = (hash ^ (hash >>> 13)) * 0x5BD1E995L;
        return ((hash ^ (hash >>> 15)) & 0xFFFF) / 65535.0;
    }
}
