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

    static final int SLOT = 18, GAP = 12, ROOM = GuideBookScreen.TEXT_HEIGHT - 22; // a slot, the room for a sign between slots, a page under its title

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

    record Topic(String name, ItemStack icon, List<Page> pages) {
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

    // Lines of small text 'text' wraps to on a page.
    static int lines(Text text) {
        return MinecraftClient.getInstance().textRenderer.wrapLines(text, (int) (GuideBookScreen.TEXT_WIDTH / GuideBookScreen.SMALL)).size();
    }

    static int paragraph(Text text) {
        return (int) Math.ceil(lines(text) * 10 * GuideBookScreen.SMALL);
    }

    // How far down the page a part takes the next one (ExplorationBookScreen draws them to these heights).
    static int height(Part part) {
        return switch (part) {
            case Grid grid -> 3 * SLOT + 6;
            case Step step -> SLOT + 2 + (step.advancement() == null ? 0 : 9);
            case Icons icons -> SLOT + 5;
            case Fact fact -> paragraph(fact.text()) + 3;
            case Row row -> SLOT + 1;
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
            if (used + height(part) > ROOM && !page.isEmpty()) {
                pages.add(page(title, pages.size(), page));
                page = new ArrayList<>();
                used = 0;
            }
            page.add(part);
            used += height(part);
        }
        int tailHeight = tail.stream().mapToInt(BookParts::height).sum();
        if (used + tailHeight > ROOM && !page.isEmpty()) {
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
        return new Page(Text.literal(index == 0 ? title : title + " (" + (index + 1) + ")"), List.copyOf(parts));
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
