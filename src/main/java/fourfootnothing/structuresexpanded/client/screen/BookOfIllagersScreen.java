package fourfootnothing.structuresexpanded.client.screen;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.item.BookOfIllagers;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.BookScreen;
import net.minecraft.client.gui.widget.PageTurnWidget;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potions;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

// The Book of Factions guide (item id still book_of_illagers), laid out like TerraFirmaCraft's field guide on vanilla book pages: two pages of the written
// book texture (the left one mirrored, bindings meeting in the middle), small dark-brown text. Contents spread: title +
// intro on the left, the factions to pick on the right. A faction's spread lists its ranks over both pages (6 per spread, the right
// arrow turns to the next); the left arrow goes back.
public class BookOfIllagersScreen extends Screen {

    private static final int PAGE_U = 20, PAGE_WIDTH = 146, PAGE_HEIGHT = 182; // the page inside vanilla's book.png (binding on its left)
    private static final int MARGIN = 16, TEXT_WIDTH = PAGE_WIDTH - 2 * MARGIN;
    private static final float SMALL = 0.75F; // body text scale
    private static final int RANKS_PER_SPREAD = 6; // 3 per page is what fits
    private static final int TITLE = 0xFF3B2412, INK = 0xFF4A3520, FAINT = 0xFF8C6E4A, HOVER = 0x22603A1A;
    private static final int RED = 0xFFA01818, BLUE = 0xFF2B4C9E, GREEN = 0xFF3E7A22;
    private static final String GENERAL_BANNER = """
            {"id":"minecraft:red_banner","components":{"minecraft:banner_patterns":[{"pattern":"minecraft:skull","color":"black"},\
            {"pattern":"minecraft:triangles_bottom","color":"black"},{"pattern":"minecraft:triangles_top","color":"black"}]}}""";
    private static final String GREEN_BANNER = """
            {"id":"minecraft:lime_banner","components":{"minecraft:banner_patterns":[{"pattern":"minecraft:border","color":"green"},\
            {"pattern":"minecraft:rhombus","color":"green"},{"pattern":"minecraft:circle","color":"pink"},{"pattern":"minecraft:flower","color":"magenta"}]}}""";
    private static final String INTRO = "Notes on the factions roaming the land: who leads them, who follows, "
            + "and what each rank can do. Choose a faction to read about its ranks.";

    private record Rank(ItemStack icon, String name, String description) {
    }

    private record Faction(String name, int colour, ItemStack icon, List<Rank> ranks) {
    }

    private record Link(int x, int y, int width, int height, Faction faction) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private List<Faction> factions;
    @Nullable
    private Faction faction; // null = the contents spread
    private int spread;      // a faction's ranks go 6 per spread
    private final List<Link> links = new ArrayList<>();

    public BookOfIllagersScreen() {
        super(Text.translatable("item.structuresexpanded.book_of_illagers"));
    }

    // Client side: using the book opens this screen.
    public static void register() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClient() && player.getStackInHand(hand).isOf(BookOfIllagers.ITEM)) {
                MinecraftClient.getInstance().setScreen(new BookOfIllagersScreen());
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });
    }

    private int left() {
        return width / 2 - PAGE_WIDTH;
    }

    private int top() {
        return (height - PAGE_HEIGHT) / 2;
    }

    @Override
    protected void init() {
        if (factions == null) {
            factions = factions(client.world.getRegistryManager());
        }
        if (faction != null) {
            addDrawableChild(new PageTurnWidget(left() + MARGIN, top() + PAGE_HEIGHT + 6, false,
                    button -> show(spread > 0 ? faction : null, spread - 1), true));
            if ((spread + 1) * RANKS_PER_SPREAD < faction.ranks().size()) {
                addDrawableChild(new PageTurnWidget(left() + 2 * PAGE_WIDTH - MARGIN - 23, top() + PAGE_HEIGHT + 6, true,
                        button -> show(faction, spread + 1), true));
            }
        }
    }

    private void show(@Nullable Faction faction, int spread) {
        this.faction = faction;
        this.spread = Math.max(0, spread);
        clearAndInit();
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
        int leftPage = left() + MARGIN, rightPage = left() + PAGE_WIDTH + MARGIN, y = top() + MARGIN;
        if (faction == null) {
            header(context, title, leftPage, y);
            paragraph(context, INTRO, leftPage, y + 24, INK);
            header(context, Text.literal("Factions"), rightPage, y);
            int row = y + 24;
            for (Faction choice : factions) {
                Link link = new Link(rightPage - 2, row - 2, TEXT_WIDTH + 4, 20, choice);
                links.add(link);
                if (link.contains(mouseX, mouseY)) {
                    context.fill(link.x(), link.y(), link.x() + link.width(), link.y() + link.height(), HOVER);
                }
                context.drawItem(choice.icon(), rightPage, row);
                context.drawText(textRenderer, Text.literal(choice.name()), rightPage + 20, row + 4, choice.colour(), false);
                row += 22;
            }
            return;
        }
        List<Rank> all = faction.ranks();
        List<Rank> ranks = all.subList(spread * RANKS_PER_SPREAD, Math.min(all.size(), (spread + 1) * RANKS_PER_SPREAD));
        int split = (ranks.size() + 1) / 2;
        header(context, Text.literal(faction.name()), leftPage, y);
        header(context, Text.literal("Ranks"), rightPage, y);
        ranks(context, ranks.subList(0, split), leftPage, y + 24);
        ranks(context, ranks.subList(split, ranks.size()), rightPage, y + 24);
    }

    private void ranks(DrawContext context, List<Rank> ranks, int x, int y) {
        for (Rank rank : ranks) {
            context.drawItem(rank.icon(), x, y);
            context.drawText(textRenderer, Text.literal(rank.name()).formatted(Formatting.BOLD), x + 20, y + 4, faction.colour(), false);
            y = paragraph(context, rank.description(), x, y + 19, INK) + 7;
        }
    }

    // A page title, centred, with a thin rule under it.
    private void header(DrawContext context, Text text, int x, int y) {
        context.drawText(textRenderer, text, x + (TEXT_WIDTH - textRenderer.getWidth(text)) / 2, y, TITLE, false);
        context.drawHorizontalLine(x + 8, x + TEXT_WIDTH - 8, y + 12, FAINT);
    }

    // Small wrapped body text; returns the y below it.
    private int paragraph(DrawContext context, String text, int x, int y, int colour) {
        List<OrderedText> lines = textRenderer.wrapLines(Text.literal(text), (int) (TEXT_WIDTH / SMALL));
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, y);
        context.getMatrices().scale(SMALL, SMALL);
        for (int i = 0; i < lines.size(); i++) {
            context.drawText(textRenderer, lines.get(i), 0, i * 10, colour, false);
        }
        context.getMatrices().popMatrix();
        return y + (int) Math.ceil(lines.size() * 10 * SMALL);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Link link : links) {
            if (link.contains(mouseX, mouseY)) {
                show(link.faction(), 0);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static List<Faction> factions(RegistryWrapper.WrapperLookup registries) {
        ItemStack blue = banner(registries, ScoutParties.ILLUSIONER_BANNER);
        ItemStack skull = banner(registries, ScoutParties.SKULL_BANNER);
        return List.of(
                new Faction("Alexnoseder's Army", RED, banner(registries, GENERAL_BANNER), List.of(
                        new Rank(new ItemStack(Items.IRON_AXE), "Soldier", "Lowest rank in Alexnoseder's forces."),
                        new Rank(banner(registries, ScoutParties.STRIPED_BANNER), "Officer", "Controls 4 illagers, has improved strength and health."),
                        new Rank(skull.copy(), "Commander", "Controls 2 officers and a ravager."),
                        new Rank(banner(registries, IllagossaBoss.AIR_RIDERS_BANNER), "Air Riders", "Soldiers of Alexnoseder's air division."),
                        new Rank(banner(registries, GENERAL_BANNER), "General", "For Alexnoseder only."))),
                new Faction("Illusioner's Cult", BLUE, blue, List.of(
                        new Rank(PotionContentsComponent.createStack(Items.POTION, Potions.WATER), "Soldier", "Lowest rank in the Illusioner's cult."),
                        new Rank(new ItemStack(Items.BONE), "Handler", "Handles 4 wolves."),
                        new Rank(new ItemStack(Items.CHAINMAIL_HELMET), "Stray", "Undead archer summoned by a Conjurer."),
                        new Rank(new ItemStack(Items.SADDLE), "Commander", "Commands scout parties and rides a ravager."),
                        new Rank(blue.copy(), "Conjurer", "Uses ancient magic to cast attacks and summon minions."),
                        new Rank(new ItemStack(Items.ICE), "Illusioner's Pupil", "A young evoker, tutored by the Illusioner."),
                        new Rank(blue.copy(), "Warlock", "The Illusioner themself."))),
                new Faction("Nature's Followers", GREEN, banner(registries, GREEN_BANNER), List.of(
                        new Rank(new ItemStack(Items.GLOW_BERRIES), "Glowers", "Harnesses the glow of the berries."))));
    }

    private static ItemStack banner(RegistryWrapper.WrapperLookup registries, String json) {
        return ItemStack.CODEC.parse(registries.getOps(JsonOps.INSTANCE), JsonParser.parseString(json)).result().orElse(new ItemStack(Items.WHITE_BANNER));
    }
}
