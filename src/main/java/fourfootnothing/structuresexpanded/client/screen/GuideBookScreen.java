package fourfootnothing.structuresexpanded.client.screen;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.BookScreen;
import net.minecraft.client.gui.widget.PageTurnWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Our guide book (the Book of Exploration), laid out like TerraFirmaCraft's field guide on vanilla book pages: two
// pages of the written book texture (the left one mirrored, bindings meeting in the middle), small dark-brown text, clickable icon links.
public abstract class GuideBookScreen extends Screen {

    protected static final int PAGE_U = 20, PAGE_WIDTH = 146, PAGE_HEIGHT = 182; // the page inside vanilla's book.png (binding on its left)
    protected static final int MARGIN = 16, TEXT_WIDTH = PAGE_WIDTH - 2 * MARGIN, TEXT_HEIGHT = PAGE_HEIGHT - 2 * MARGIN;
    protected static final float SMALL = 0.75F; // body text scale
    protected static final int TITLE = 0xFF3B2412, INK = 0xFF4A3520, FAINT = 0xFF8C6E4A, HOVER = 0x22603A1A;

    protected record Link(int x, int y, int width, int height, Runnable action) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private final List<Link> links = new ArrayList<>();
    private int lowest; // the lowest y anything on these pages reached this frame
    private final List<String> headers = new ArrayList<>(); // this frame's page titles, for the overflow warning
    private static final Set<String> WARNED = new HashSet<>(); // pages already reported running off the paper

    protected GuideBookScreen(Text title) {
        super(title);
    }

    // Both pages' content; leftPage / rightPage / y are the top-left text corners.
    protected abstract void drawPages(DrawContext context, int leftPage, int rightPage, int y, int mouseX, int mouseY);

    protected int left() {
        return width / 2 - PAGE_WIDTH;
    }

    protected int top() {
        return (height - PAGE_HEIGHT) / 2;
    }

    // The page-turn arrows under the book (call from init); null = no arrow.
    protected void arrows(@Nullable Runnable back, @Nullable Runnable forward) {
        if (back != null) {
            addDrawableChild(new PageTurnWidget(left() + MARGIN, top() + PAGE_HEIGHT + 6, false, button -> back.run(), true));
        }
        if (forward != null) {
            addDrawableChild(new PageTurnWidget(left() + 2 * PAGE_WIDTH - MARGIN - 23, top() + PAGE_HEIGHT + 6, true, button -> forward.run(), true));
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        int x = left(), y = top();
        // Left page: the same page read right to left (a negative region width mirrors it), so both bindings meet at the spine.
        context.drawTexture(RenderPipelines.GUI_TEXTURED, BookScreen.BOOK_TEXTURE, x, y, PAGE_U + PAGE_WIDTH, 0, PAGE_WIDTH, PAGE_HEIGHT, -PAGE_WIDTH, PAGE_HEIGHT, 256, 256);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, BookScreen.BOOK_TEXTURE, x + PAGE_WIDTH, y, PAGE_U, 0, PAGE_WIDTH, PAGE_HEIGHT, PAGE_WIDTH, PAGE_HEIGHT, 256, 256);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        links.clear();
        lowest = 0;
        headers.clear();
        drawPages(context, left() + MARGIN, left() + PAGE_WIDTH + MARGIN, top() + MARGIN, mouseX, mouseY);
        if (overflow() > 0 && FabricLoader.getInstance().isDevelopmentEnvironment() && WARNED.add(title.getString() + headers)) {
            Structuresexpanded.LOGGER.warn("{} runs {}px off the page: {}", title.getString(), overflow(), headers); // shorten the text or split the page
        }
    }

    // An icon + name row that runs 'action' when clicked (20 high, hover shade).
    protected void link(DrawContext context, int x, int y, ItemStack icon, Text name, int colour, int mouseX, int mouseY, Runnable action) {
        Link link = new Link(x - 2, y - 2, TEXT_WIDTH + 4, 20, action);
        links.add(link);
        if (link.contains(mouseX, mouseY)) {
            context.fill(link.x(), link.y(), link.x() + link.width(), link.y() + link.height(), HOVER);
        }
        drawItem(context, icon, x, y);
        line(context, name, x + 20, y + 4, TEXT_WIDTH - 20, colour);
    }

    // Small text that runs 'action' when clicked (darker on hover); outside the text area, so it never counts as overflow.
    protected void textLink(DrawContext context, Text text, int x, int y, int mouseX, int mouseY, Runnable action) {
        Link link = new Link(x - 1, y - 1, (int) (textRenderer.getWidth(text) * SMALL) + 2, 9, action);
        links.add(link);
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, y);
        context.getMatrices().scale(SMALL, SMALL);
        context.drawText(textRenderer, text, 0, 0, link.contains(mouseX, mouseY) ? TITLE : FAINT, false);
        context.getMatrices().popMatrix();
    }

    // An item on the page (16 x 16).
    protected void drawItem(DrawContext context, ItemStack stack, int x, int y) {
        context.drawItem(stack, x, y);
        reached(y + 16);
    }

    // Something the page drew reaches down to y.
    protected void reached(int y) {
        lowest = Math.max(lowest, y);
    }

    // How far the pages' content ran past the bottom of the paper (0: it fits); a dev client logs any page that does.
    private int overflow() {
        return Math.max(0, lowest - (top() + MARGIN + TEXT_HEIGHT));
    }

    // A page title, centred, with a thin rule under it.
    protected void header(DrawContext context, Text text, int x, int y) {
        headers.add(text.getString());
        line(context, text, x + Math.max(0, TEXT_WIDTH - textRenderer.getWidth(text)) / 2, y, TEXT_WIDTH, TITLE);
        context.drawHorizontalLine(x + 8, x + TEXT_WIDTH - 8, y + 12, FAINT);
    }

    // Small wrapped body text; returns the y below it.
    protected int paragraph(DrawContext context, Text text, int x, int y, int colour) {
        List<OrderedText> lines = textRenderer.wrapLines(text, (int) (TEXT_WIDTH / SMALL));
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, y);
        context.getMatrices().scale(SMALL, SMALL);
        for (int i = 0; i < lines.size(); i++) {
            context.drawText(textRenderer, lines.get(i), 0, i * 10, colour, false);
        }
        context.getMatrices().popMatrix();
        reached(y + (int) Math.ceil(lines.size() * 10 * SMALL));
        return y + (int) Math.ceil(lines.size() * 10 * SMALL);
    }

    // One line of text, shrunk (kept vertically centred) when it's wider than 'width', so it stays on the page.
    protected void line(DrawContext context, Text text, int x, int y, int width, int colour) {
        line(context, text, x, y, width, colour, 1);
    }

    // Same, at most 'scale' size (SMALL for body text).
    protected void line(DrawContext context, Text text, int x, int y, int width, int colour, float maxScale) {
        float scale = Math.min(maxScale, (float) width / textRenderer.getWidth(text));
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, y + (1 - scale) * 4);
        context.getMatrices().scale(scale, scale);
        context.drawText(textRenderer, text, 0, 0, colour, false);
        context.getMatrices().popMatrix();
        reached(y + (int) Math.ceil(9 * scale));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Link link : links) {
            if (link.contains(mouseX, mouseY)) {
                link.action().run();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
