package fourfootnothing.structuresexpanded.client.screen;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

// What the Book of Exploration is made of: chapters (a menu of sub-chapters or of topics), topics (an entry's pages, read on from one
// topic into the next) and pages (a title and parts drawn top to bottom by ExplorationBookScreen). paged() splits parts over as many
// pages as they need, so nothing runs off the paper.
final class BookParts {

    static final int SLOT = 18, GAP = 12, ROW_TEXT = GuideBookScreen.TEXT_WIDTH - SLOT - 4; // a slot, the room for a sign between slots, a row's text width

    private BookParts() {
    }

    record Chapter(String name, ItemStack icon, @Nullable String intro, List<Chapter> parts, List<Topic> topics) {
        static Chapter of(String name, ItemStack icon, @Nullable String intro, List<Chapter> parts) {
            return new Chapter(name, icon, intro, parts, List.of());
        }

        static Chapter topics(String name, ItemStack icon, @Nullable String intro, List<Topic> topics) {
            return new Chapter(name, icon, intro, List.of(), topics);
        }
    }

    // Opened on its own: its pages only, back to the menu after the first. Recipe pages that fit together share a page.
    record Topic(String name, ItemStack icon, List<Page> pages) {
        Topic {
            pages = stack(pages);
        }
    }

    record Page(Text title, List<Part> parts) {
    }

    sealed interface Part permits Grid, Step, Icons, Fact, Row, Rank, Unlock, Gap {
    }

    // A 3x3 crafting grid (each cell cycles through its choices) and what it makes.
    record Grid(List<List<ItemStack>> cells, ItemStack result) implements Part {
    }

    // first + second -> made ("in" for a furnace or stonecutter); advancement: shown on a line under it (anvil levels that each need one).
    record Step(ItemStack first, String sign, ItemStack second, ItemStack made, @Nullable String advancement) implements Part {
        Step(ItemStack first, ItemStack second, ItemStack made) {
            this(first, "+", second, made, null);
        }
    }

    // A centred row of slots: an item, or a set's pieces / an item's forms side by side (names on hover).
    record Icons(List<ItemStack> stacks) implements Part {
    }

    // Small wrapped text.
    record Fact(Text text, int colour) implements Part {
    }

    // An item (cycling through 'stacks') with a line of text beside it.
    record Row(List<ItemStack> stacks, Text text) implements Part {
    }

    // An icon, a bold coloured name and a paragraph under it (a faction's ranks).
    record Rank(ItemStack icon, Text name, int colour, Text text) implements Part {
    }

    // "Unlocked by:" and each advancement's title and description; none: "No advancement needed."
    record Unlock(List<String> advancements) implements Part {
    }

    record Gap(int height) implements Part {
    }

    static Fact fact(String label, String value) {
        return new Fact(Text.empty().append(Text.literal(label + ": ").formatted(Formatting.BOLD)).append(value), GuideBookScreen.INK);
    }

    static Fact text(String text) {
        return new Fact(Text.literal(text), GuideBookScreen.INK);
    }

    // Lines of small text 'text' wraps to in 'width'.
    static int lines(Text text, int width) {
        return MinecraftClient.getInstance().textRenderer.wrapLines(text, (int) (width / GuideBookScreen.SMALL)).size();
    }

    static int paragraph(Text text) {
        return (int) Math.ceil(lines(text, GuideBookScreen.TEXT_WIDTH) * 10 * GuideBookScreen.SMALL);
    }

    // Room under a page's title.
    static int room(Text title) {
        return GuideBookScreen.TEXT_HEIGHT - GuideBookScreen.headerHeight(title);
    }

    // The line under an anvil step that needs an advancement.
    static Text stepAdvancement(String path) {
        Text[] text = BookData.advancement(path);
        return Text.empty().append(text[0].copy().formatted(Formatting.BOLD)).append(": ").append(text[1]);
    }

    // How far down the page a part takes the next one (ExplorationBookScreen draws them to these heights).
    static int height(Part part) {
        return switch (part) {
            case Grid grid -> 3 * SLOT + 6;
            case Step step -> SLOT + 2 + (step.advancement() == null ? 0 : paragraph(stepAdvancement(step.advancement())) + 2);
            case Icons icons -> SLOT + 5;
            case Fact fact -> paragraph(fact.text()) + 3;
            case Row row -> lines(row.text(), ROW_TEXT) <= 2 ? SLOT + 1 : (int) Math.ceil(lines(row.text(), ROW_TEXT) * 10 * GuideBookScreen.SMALL) + 3;
            case Rank rank -> 19 + paragraph(rank.text()) + 7;
            case Unlock unlock -> unlock.advancements().isEmpty() ? paragraph(Text.literal("No advancement needed."))
                    : paragraph(Text.literal("Unlocked by:")) + 1 + unlock.advancements().stream().mapToInt(path -> {
                Text[] text = BookData.advancement(path);
                return paragraph(text[0].copy().formatted(Formatting.BOLD)) + paragraph(text[1]) + 3;
            }).sum();
            case Gap gap -> gap.height();
        };
    }

    // head on the first page, then body over as many pages as it needs, tail kept together on the last ("Name (2)" after the first).
    static List<Page> paged(String title, List<? extends Part> head, List<? extends Part> body, List<? extends Part> tail) {
        List<Page> pages = new ArrayList<>();
        List<Part> page = new ArrayList<>(head);
        int used = head.stream().mapToInt(BookParts::height).sum();
        for (Part part : body) {
            if (used + height(part) > room(title(title, pages.size())) && !page.isEmpty()) {
                pages.add(page(title, pages.size(), page));
                page = new ArrayList<>();
                used = 0;
            }
            page.add(part);
            used += height(part);
        }
        int tailHeight = tail.stream().mapToInt(BookParts::height).sum();
        if (used + tailHeight > room(title(title, pages.size())) && !page.isEmpty()) {
            pages.add(page(title, pages.size(), page));
            page = new ArrayList<>();
        }
        page.addAll(tail);
        pages.add(page(title, pages.size(), page));
        return pages;
    }

    static List<Page> paged(String title, List<? extends Part> parts) {
        return paged(title, List.of(), parts, List.of());
    }

    private static Page page(String title, int index, List<Part> parts) {
        return new Page(title(title, index), List.copyOf(parts));
    }

    private static Text title(String title, int index) {
        return Text.literal(index == 0 ? title : title + " (" + (index + 1) + ")");
    }

    // Recipe pages (a grid or steps) that fit on one page together: one page, each recipe under its own name when that changes, a shared
    // "Unlocked by" said once (Iridium's four furnace and blast furnace recipes on one page).
    static List<Page> stack(List<Page> pages) {
        List<Page> stacked = new ArrayList<>();
        Page current = null;
        String last = "";
        for (Page page : pages) {
            if (current != null && isRecipe(current) && isRecipe(page)) {
                List<Part> parts = new ArrayList<>(current.parts());
                if (parts.getLast() instanceof Unlock unlock && unlock.equals(page.parts().getLast())) {
                    parts.removeLast();
                }
                if (!page.title().getString().equals(last)) {
                    parts.add(new Gap(4));
                    parts.add(new Fact(page.title().copy().formatted(Formatting.BOLD), GuideBookScreen.INK));
                }
                parts.addAll(page.parts());
                if (parts.stream().mapToInt(BookParts::height).sum() <= room(current.title())) {
                    current = new Page(current.title(), List.copyOf(parts));
                    last = page.title().getString();
                    continue;
                }
            }
            if (current != null) {
                stacked.add(current);
            }
            current = page;
            last = page.title().getString();
        }
        if (current != null) {
            stacked.add(current);
        }
        return stacked;
    }

    private static boolean isRecipe(Page page) {
        return page.parts().stream().anyMatch(part -> part instanceof Grid || part instanceof Step);
    }

    // A topic of one item: its icon(s), labelled facts, what it does, then any recipe pages.
    static Topic item(String name, List<ItemStack> icons, List<Fact> facts, @Nullable String does, List<Page> recipes) {
        List<Part> body = new ArrayList<>(facts);
        if (does != null) {
            body.add(text(does));
        }
        return new Topic(name, icons.getFirst(), Stream.concat(paged(name, List.of(new Icons(icons)), body, List.of()).stream(), recipes.stream()).toList());
    }

    // A topic with one page per recipe, named after the first.
    static Topic recipes(List<Page> pages) {
        return new Topic(pages.getFirst().title().getString(), icon(pages.getFirst()), pages);
    }

    // What a page shows first: its result, first step's product or first icon.
    static ItemStack icon(Page page) {
        for (Part part : page.parts()) {
            switch (part) {
                case Grid grid -> {
                    return grid.result();
                }
                case Step step -> {
                    return step.made();
                }
                case Icons icons -> {
                    return icons.stacks().getFirst();
                }
                case Row row -> {
                    return row.stacks().getFirst();
                }
                default -> {
                }
            }
        }
        return ItemStack.EMPTY;
    }
}
