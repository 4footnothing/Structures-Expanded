package fourfootnothing.structuresexpanded.client.screen;

import fourfootnothing.structuresexpanded.client.screen.BookParts.Chapter;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Page;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Part;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Topic;
import fourfootnothing.structuresexpanded.item.ExplorationBook;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import static fourfootnothing.structuresexpanded.client.screen.BookParts.GAP;
import static fourfootnothing.structuresexpanded.client.screen.BookParts.SLOT;

// The Book of Exploration (layout from GuideBookScreen): chapters Structures, Mobs, Items, Flora, Biomes and Crafting, each a menu of
// sub-chapters or topics (6 links a page; a small chapter has its intro on the left, links on the right). A topic opens its own pages only;
// turning back past its first, or the "< name" button under the book, goes back to the menu it came from. Contents: ExplorationBook* builders.
public class ExplorationBookScreen extends GuideBookScreen {

    private static final int SLOT_DARK = 0xFF373737, SLOT_LIGHT = 0xFFFFFFFF, SLOT_FILL = 0xFF8B8B8B; // vanilla slot colours
    private static final int LINK = 22; // a link row
    private static final String INTRO = "Everything Structures Expanded adds: where its structures stand, the mobs and bosses in them, "
            + "what they drop, its items, flora and biomes, and every recipe and brew. Choose a chapter.";

    private record Place(Chapter chapter, @Nullable Topic topic, int spread) {
    }

    private record Choice(String name, ItemStack icon, Runnable action) {
    }

    private Chapter root, chapter;
    @Nullable
    private Topic topic; // being read (null: the chapter's menu)
    private int spread;
    private final Deque<Place> up = new ArrayDeque<>(); // where "<" goes
    @Nullable
    private ItemStack hovered;

    public ExplorationBookScreen() {
        super(Text.translatable("item.structuresexpanded.book_of_exploration"));
    }

    // Client side: using the book opens this screen.
    public static void register() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClient() && player.getStackInHand(hand).isOf(ExplorationBook.ITEM)) {
                MinecraftClient.getInstance().setScreen(new ExplorationBookScreen());
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });
    }

    private static Chapter contents(RegistryWrapper.WrapperLookup registries) {
        return Chapter.of("Book of Exploration", new ItemStack(ExplorationBook.ITEM), INTRO, List.of(ExplorationBookStructures.chapter(),
                ExplorationBookMobs.chapter(registries), ExplorationBookItems.chapter(registries), ExplorationBookFlora.chapter(registries),
                ExplorationBookBiomes.chapter(), ExplorationBookCrafting.chapter(registries)));
    }

    @Override
    protected void init() {
        if (root == null) {
            root = chapter = contents(client.world.getRegistryManager());
        }
        Runnable back = spread > 0 ? () -> go(chapter, topic, spread - 1) : up.isEmpty() ? null : this::back;
        boolean more = topic != null ? (spread + 1) * 2 < topic.pages().size() : !hasIntro() && (spread + 1) * 2 * links() < choices().size();
        arrows(back, more ? () -> go(chapter, topic, spread + 1) : null);
        if (!up.isEmpty()) { // "< where it goes back to", under the book between the arrows
            Place place = up.peek();
            Text label = Text.literal("< " + (place.chapter() == root ? "Contents" : place.chapter().name()));
            int buttonWidth = Math.min(textRenderer.getWidth(label) + 16, 2 * PAGE_WIDTH - 2 * MARGIN - 60);
            addDrawableChild(ButtonWidget.builder(label, button -> back()).dimensions(width / 2 - buttonWidth / 2, top() + PAGE_HEIGHT + 4, buttonWidth, 20).build());
        }
    }

    private void open(Chapter next) {
        up.push(new Place(chapter, topic, spread));
        go(next, null, 0);
    }

    private void read(Topic next) {
        up.push(new Place(chapter, topic, spread));
        go(chapter, next, 0);
    }

    private void back() {
        Place place = up.pop();
        go(place.chapter(), place.topic(), place.spread());
    }

    private void go(Chapter chapter, @Nullable Topic topic, int spread) {
        this.chapter = chapter;
        this.topic = topic;
        this.spread = Math.max(0, spread);
        clearAndInit();
    }

    // A chapter's menu: its sub-chapters, or its topics.
    private List<Choice> choices() {
        List<Choice> choices = new ArrayList<>();
        for (Chapter part : chapter.parts()) {
            choices.add(new Choice(part.name(), part.icon(), () -> open(part)));
        }
        for (Topic next : chapter.topics()) {
            choices.add(new Choice(next.name(), next.icon(), () -> read(next)));
        }
        return choices;
    }

    private Text menuTitle() {
        return chapter == root ? title : Text.literal(chapter.name());
    }

    // Links a page holds under the menu's title (6 under a one-line one).
    private int links() {
        return (TEXT_HEIGHT - headerHeight(menuTitle()) - 2 - 16) / LINK + 1;
    }

    private boolean hasIntro() {
        return chapter.intro() != null && chapter.parts().size() + chapter.topics().size() <= links();
    }

    @Override
    protected void drawPages(DrawContext context, int leftPage, int rightPage, int y, int mouseX, int mouseY) {
        hovered = null;
        if (topic != null) {
            for (int side = 0; side < 2 && spread * 2 + side < topic.pages().size(); side++) {
                page(context, topic.pages().get(spread * 2 + side), side == 0 ? leftPage : rightPage, y, mouseX, mouseY);
            }
        } else {
            menu(context, leftPage, rightPage, y, mouseX, mouseY);
        }
        if (hovered != null) {
            context.drawItemTooltip(textRenderer, hovered, mouseX, mouseY);
        }
    }

    private void menu(DrawContext context, int leftPage, int rightPage, int y, int mouseX, int mouseY) {
        List<Choice> choices = choices();
        int top = y + header(context, menuTitle(), leftPage, y) + 2;
        if (hasIntro()) {
            paragraph(context, Text.literal(chapter.intro()), leftPage, top, INK);
            links(context, choices, rightPage, y + header(context, Text.literal("Contents"), rightPage, y) + 2, mouseX, mouseY);
            return;
        }
        int links = links(), from = spread * 2 * links;
        links(context, choices.subList(Math.min(from, choices.size()), Math.min(from + links, choices.size())), leftPage, top, mouseX, mouseY);
        links(context, choices.subList(Math.min(from + links, choices.size()), Math.min(from + 2 * links, choices.size())), rightPage, top, mouseX, mouseY);
    }

    private void links(DrawContext context, List<Choice> choices, int x, int y, int mouseX, int mouseY) {
        for (Choice choice : choices) {
            link(context, x, y, choice.icon(), Text.literal(choice.name()), TITLE, mouseX, mouseY, choice.action());
            y += LINK;
        }
    }

    // A page's parts top to bottom, each BookParts.height high.
    private void page(DrawContext context, Page page, int x, int y, int mouseX, int mouseY) {
        int at = y + header(context, page.title(), x, y);
        for (Part part : page.parts()) {
            draw(context, part, x, at, mouseX, mouseY);
            at += BookParts.height(part);
        }
    }

    private void draw(DrawContext context, Part part, int x, int at, int mouseX, int mouseY) {
        switch (part) {
            case BookParts.Grid grid -> {
                int gridX = x + (TEXT_WIDTH - 4 * SLOT - GAP) / 2;
                for (int i = 0; i < grid.cells().size(); i++) {
                    slot(context, cycle(grid.cells().get(i)), gridX + i % 3 * SLOT, at + i / 3 * SLOT, mouseX, mouseY);
                }
                sign(context, "->", gridX + 3 * SLOT, at + SLOT);
                slot(context, grid.result(), gridX + 3 * SLOT + GAP, at + SLOT, mouseX, mouseY);
            }
            case BookParts.Step step -> {
                int stepX = x + (TEXT_WIDTH - 3 * SLOT - 2 * GAP) / 2;
                slot(context, step.first(), stepX, at, mouseX, mouseY);
                sign(context, step.sign(), stepX + SLOT, at);
                slot(context, step.second(), stepX + SLOT + GAP, at, mouseX, mouseY);
                sign(context, "->", stepX + 2 * SLOT + GAP, at);
                slot(context, step.made(), stepX + 2 * (SLOT + GAP), at, mouseX, mouseY);
                if (step.advancement() != null) {
                    paragraph(context, BookParts.stepAdvancement(step.advancement()), x, at + SLOT + 2, INK);
                }
            }
            case BookParts.Icons icons -> {
                int rowX = x + (TEXT_WIDTH - icons.stacks().size() * SLOT) / 2;
                for (int i = 0; i < icons.stacks().size(); i++) {
                    slot(context, icons.stacks().get(i), rowX + i * SLOT, at, mouseX, mouseY);
                }
            }
            case BookParts.Fact fact -> paragraph(context, fact.text(), x, at, fact.colour());
            case BookParts.Row row -> {
                slot(context, cycle(row.stacks()), x, at, mouseX, mouseY);
                int lines = BookParts.lines(row.text(), BookParts.ROW_TEXT); // one line beside the slot's middle, more centred on it
                paragraph(context, row.text(), x + SLOT + 4, lines == 1 ? at + 6 : at + Math.max(1, (SLOT - (int) Math.ceil(lines * 10 * SMALL)) / 2), BookParts.ROW_TEXT, INK);
            }
            case BookParts.Rank rank -> {
                drawItem(context, rank.icon(), x, at);
                List<OrderedText> name = textRenderer.wrapLines(rank.name().copy().formatted(Formatting.BOLD), TEXT_WIDTH - 20);
                for (int i = 0; i < Math.min(2, name.size()); i++) {
                    context.drawText(textRenderer, name.get(i), x + 20, at + (name.size() == 1 ? 4 : i * 9), rank.colour(), false);
                }
                paragraph(context, rank.text(), x, at + 19, INK);
            }
            case BookParts.Unlock unlock -> {
                if (unlock.advancements().isEmpty()) {
                    paragraph(context, Text.literal("No advancement needed."), x, at, FAINT);
                    return;
                }
                at = paragraph(context, Text.literal("Unlocked by:"), x, at, FAINT) + 1;
                for (String path : unlock.advancements()) {
                    Text[] text = BookData.advancement(path);
                    at = paragraph(context, text[0].copy().formatted(Formatting.BOLD), x, at, INK);
                    at = paragraph(context, text[1], x, at, FAINT) + 3;
                }
            }
            case BookParts.Gap gap -> {
            }
        }
    }

    // A vanilla-looking slot with the item in it (hovering it shows its tooltip).
    private void slot(DrawContext context, ItemStack stack, int x, int y, int mouseX, int mouseY) {
        context.fill(x, y, x + SLOT, y + SLOT, SLOT_DARK);
        context.fill(x + 1, y + 1, x + SLOT, y + SLOT, SLOT_LIGHT);
        context.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, SLOT_FILL);
        reached(y + SLOT);
        if (stack.isEmpty()) {
            return;
        }
        context.drawItem(stack, x + 1, y + 1);
        context.drawStackOverlay(textRenderer, stack, x + 1, y + 1);
        if (mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT) {
            hovered = stack;
        }
    }

    // "+", "in" or "->" centred in the gap after a slot.
    private void sign(DrawContext context, String sign, int x, int y) {
        context.drawText(textRenderer, sign, x + (GAP - textRenderer.getWidth(sign)) / 2 + 1, y + 5, INK, false);
    }

    private static ItemStack cycle(List<ItemStack> choices) {
        return choices.isEmpty() ? ItemStack.EMPTY : choices.get((int) (Util.getMeasuringTimeMs() / 1000 % choices.size()));
    }
}
