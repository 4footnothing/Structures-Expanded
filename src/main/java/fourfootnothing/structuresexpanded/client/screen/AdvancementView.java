package fourfootnothing.structuresexpanded.client.screen;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

// The advancements window sized to the screen (vanilla's is a fixed 252 x 140) and the zoom of its trees (scroll wheel or +/-),
// shared by AdvancementsScreenMixin, AdvancementTabMixin and AdvancementTabTypeMixin.
public final class AdvancementView {

    private static final int VANILLA_WIDTH = 252, VANILLA_HEIGHT = 140;
    private static final int SIDE = 9, TOP = 18, BOTTOM = 9; // the window texture's frame around the page
    private static final int MARGIN_X = 20, MARGIN_Y = 28;    // room around the window (tabs sit above it)
    private static final float MIN_ZOOM = 0.3F, MAX_ZOOM = 1.0F, ZOOM_STEP = 1.15F;

    private static int width = VANILLA_WIDTH, height = VANILLA_HEIGHT;
    private static float zoom = 1.0F;
    public static boolean zooming; // the tab's move() is keeping the page's middle in place while zooming, not a drag

    public static void resize(int screenWidth, int screenHeight) {
        width = Math.max(VANILLA_WIDTH, screenWidth - 2 * MARGIN_X);
        height = Math.max(VANILLA_HEIGHT, screenHeight - 2 * MARGIN_Y);
    }

    public static int width() {
        return width;
    }

    public static int height() {
        return height;
    }

    public static int pageWidth() {
        return width - 2 * SIDE;
    }

    public static int pageHeight() {
        return height - TOP - BOTTOM;
    }

    public static float zoom() {
        return zoom;
    }

    // Zooms in (steps > 0) or out; returns the old zoom divided by the new one (1 if nothing changed).
    public static float zoomBy(double steps) {
        float old = zoom;
        zoom = Math.clamp((float) (zoom * Math.pow(ZOOM_STEP, steps)), MIN_ZOOM, MAX_ZOOM);
        return old / zoom;
    }

    // The window texture with its frame kept as is and the edges stretched to the window's size (the page area is see-through).
    public static void drawWindow(DrawContext context, RenderPipeline pipeline, Identifier texture, int x, int y) {
        int inner = VANILLA_WIDTH - 2 * SIDE, innerHeight = VANILLA_HEIGHT - TOP - BOTTOM;
        int right = x + width - SIDE, bottom = y + height - BOTTOM;
        part(context, pipeline, texture, x, y, SIDE, TOP, 0, 0, SIDE, TOP);
        part(context, pipeline, texture, x + SIDE, y, pageWidth(), TOP, SIDE, 0, inner, TOP);
        part(context, pipeline, texture, right, y, SIDE, TOP, VANILLA_WIDTH - SIDE, 0, SIDE, TOP);
        part(context, pipeline, texture, x, y + TOP, SIDE, pageHeight(), 0, TOP, SIDE, innerHeight);
        part(context, pipeline, texture, right, y + TOP, SIDE, pageHeight(), VANILLA_WIDTH - SIDE, TOP, SIDE, innerHeight);
        part(context, pipeline, texture, x, bottom, SIDE, BOTTOM, 0, VANILLA_HEIGHT - BOTTOM, SIDE, BOTTOM);
        part(context, pipeline, texture, x + SIDE, bottom, pageWidth(), BOTTOM, SIDE, VANILLA_HEIGHT - BOTTOM, inner, BOTTOM);
        part(context, pipeline, texture, right, bottom, SIDE, BOTTOM, VANILLA_WIDTH - SIDE, VANILLA_HEIGHT - BOTTOM, SIDE, BOTTOM);
    }

    private static void part(DrawContext context, RenderPipeline pipeline, Identifier texture, int x, int y, int w, int h, int u, int v, int regionW, int regionH) {
        context.drawTexture(pipeline, texture, x, y, u, v, w, h, regionW, regionH, 256, 256);
    }
}
