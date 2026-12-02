package fourfootnothing.structuresexpanded.client.screen;

import fourfootnothing.structuresexpanded.client.screen.BookParts.Chapter;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Page;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Part;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Topic;
import fourfootnothing.structuresexpanded.item.ExplorationBook;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryWrapper;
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
// sub-chapters or topics (12 links a spread; a small chapter has its intro on the left, links on the right). A topic opens its pages, and
// the arrows read on through the chapter's other topics; "< name" under the left page goes back up. Contents: ExplorationBook* builders.
public class ExplorationBookScreen extends GuideBookScreen {

    private static final int SLOT_DARK = 0xFF373737, SLOT_LIGHT = 0xFFFFFFFF, SLOT_FILL = 0xFF8B8B8B; // vanilla slot colours
    private static final int LINKS = 6; // a page's links
    private static final String INTRO = "Everything Structures Expanded adds: where its structures stand, the mobs and bosses in them, "
            + "what they drop, its items, flora and biomes, and every recipe and brew. Choose a chapter.";

    private record Place(Chapter chapter, boolean reading, int spread) {
    }

    private record Choice(String name, ItemStack icon, Runnable action) {
    }

    private Chapter root, chapter;
    private boolean reading; // the chapter's topics' pages, not its menu
    private int spread;
    private List<Page> pages = List.of();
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
        Runnable back = spread > 0 ? () -> go(chapter, reading, spread - 1) : up.isEmpty() ? null : this::back;
        boolean more = reading ? (spread + 1) * 2 < pages.size() : !hasIntro() && (spread + 1) * 2 * LINKS < choices().size();
        arrows(back, more ? () -> go(chapter, reading, spread + 1) : null);
    }

    private void open(Chapter next) {
        up.push(new Place(chapter, reading, spread));
        go(next, false, 0);
    }

    private void read(int page) {
        up.push(new Place(chapter, false, spread));
        go(chapter, true, page / 2);
    }

    private void back() {
        Place place = up.pop();
        go(place.chapter(), place.reading(), place.spread());
    }

    private void go(Chapter chapter, boolean reading, int spread) {
        this.chapter = chapter;
        this.reading = reading;
        this.spread = Math.max(0, spread);
        pages = reading ? chapter.topics().stream().flatMap(topic -> topic.pages().stream()).toList() : List.of();
        clearAndInit();
    }

    // A chapter's menu: its sub-chapters, or its topics (each opening at its first page).
    private List<Choice> choices() {
        List<Choice> choices = new ArrayList<>();
        for (Chapter part : chapter.parts()) {
            choices.add(new Choice(part.name(), part.icon(), () -> open(part)));
        }
        int page = 0;
        for (Topic topic : chapter.topics()) {
            int first = page;
            choices.add(new Choice(topic.name(), topic.icon(), () -> read(first)));
            page += topic.pages().size();
        }
        return choices;
    }

    private boolean hasIntro() {
        return chapter.intro() != null && chapter.parts().size() + chapter.topics().size() <= LINKS;
    }

    @Override
    protected void drawPages(DrawContext context, int leftPage, int rightPage, int y, int mouseX, int mouseY) {
        hovered = null;
        if (reading) {
            for (int side = 0; side < 2 && spread * 2 + side < pages.size(); side++) {
                page(context, pages.get(spread * 2 + side), side == 0 ? leftPage : rightPage, y, mouseX, mouseY);
            }
        } else {
            menu(context, leftPage, rightPage, y, mouseX, mouseY);
        }
        if (!up.isEmpty()) {
            Place place = up.peek();
            String to = place.chapter() == root ? "Contents" : place.chapter().name();
            textLink(context, Text.literal("< " + to), leftPage, top() + PAGE_HEIGHT - MARGIN + 3, mouseX, mouseY, this::back);
        }
        if (hovered != null) {
            context.drawItemTooltip(textRenderer, hovered, mouseX, mouseY);
        }
    }

    private void menu(DrawContext context, int leftPage, int rightPage, int y, int mouseX, int mouseY) {
        List<Choice> choices = choices();
        Text name = chapter == root ? title : Text.literal(chapter.name());
        header(context, name, leftPage, y);
        if (hasIntro()) {
            paragraph(context, Text.literal(chapter.intro()), leftPage, y + 24, INK);
            header(context, Text.literal("Contents"), rightPage, y);
            links(context, choices, rightPage, y + 24, mouseX, mouseY);
            return;
        }
        int from = spread * 2 * LINKS;
        links(context, choices.subList(Math.min(from, choices.size()), Math.min(from + LINKS, choices.size())), leftPage, y + 24, mouseX, mouseY);
        links(context, choices.subList(Math.min(from + LINKS, choices.size()), Math.min(from + 2 * LINKS, choices.size())), rightPage, y + 24, mouseX, mouseY);
    }

    private void links(DrawContext context, List<Choice> choices, int x, int y, int mouseX, int mouseY) {
        for (Choice choice : choices) {
            link(context, x, y, choice.icon(), Text.literal(choice.name()), TITLE, mouseX, mouseY, choice.action());
            y += 22;
        }
    }

    // A page's parts top to bottom, each BookParts.height high.
    private void page(DrawContext context, Page page, int x, int y, int mouseX, int mouseY) {
        header(context, page.title(), x, y);
        int at = y + 22;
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
                    Text[] text = BookData.advancement(step.advancement());
                    line(context, Text.empty().append(text[0].copy().formatted(Formatting.BOLD)).append(": ").append(text[1]), x, at + SLOT + 2, TEXT_WIDTH, INK, SMALL);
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
                line(context, row.text(), x + SLOT + 4, at + 6, TEXT_WIDTH - SLOT - 4, INK, SMALL);
            }
            case BookParts.Rank rank -> {
                drawItem(context, rank.icon(), x, at);
                line(context, rank.name().copy().formatted(Formatting.BOLD), x + 20, at + 4, TEXT_WIDTH - 20, rank.colour());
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
