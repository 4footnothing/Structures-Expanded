package fourfootnothing.structuresexpanded.client.screen;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.item.BookOfIllagers;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potions;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// The Book of Factions guide (item id still book_of_illagers; layout from GuideBookScreen). Contents spread: title +
// intro on the left, the factions to pick on the right. A faction's first page is about the faction, then its ranks (sects for
// Nature's Followers) follow 3 to a page; the right arrow turns to the next spread, the left arrow goes back.
public class BookOfIllagersScreen extends GuideBookScreen {

    private static final int RANKS_PER_PAGE = 3; // what fits
    private static final int RED = 0xFFA01818, BLUE = 0xFF2B4C9E, GREEN = 0xFF3E7A22;
    private static final String GENERAL_BANNER = """
            {"id":"minecraft:red_banner","components":{"minecraft:banner_patterns":[{"pattern":"minecraft:skull","color":"black"},\
            {"pattern":"minecraft:triangles_bottom","color":"black"},{"pattern":"minecraft:triangles_top","color":"black"}]}}""";
    private static final String GREEN_BANNER = """
            {"id":"minecraft:lime_banner","components":{"minecraft:banner_patterns":[{"pattern":"minecraft:border","color":"green"},\
            {"pattern":"minecraft:rhombus","color":"green"},{"pattern":"minecraft:circle","color":"pink"},{"pattern":"minecraft:flower","color":"magenta"}]}}""";
    private static final String INTRO = "Notes on the factions roaming the land: who leads them, who follows, "
            + "and what each rank can do. Choose a faction to read about its ranks.";

    private static final String RED_INFO = "Alexnoseder's Army is an army of illagers who formed under the valiant general Alexnoseder. "
            + "He and his army travel through the dark forests and plains on ravager back, looking for villagers to conquer. "
            + "The army is well organised, made up of fast, heavy-hitting illagers that overwhelm villagers and players alike.";
    private static final String BLUE_INFO = "The mad Illusioner gathered a cult following of mad illagers and mages who all share one goal: "
            + "spreading the world of snow. The Illusioner used its powers to build itself an Ice Shrine to live in, "
            + "a monument to its cause.";
    private static final String GREEN_INFO = "Nature's Followers are undead mobs who, inspired by the beauty of nature, help it preserve itself "
            + "and live a long, fruitful life. They have a deep connection to the land, with different sects praying to different gods "
            + "of nature and the earth.";

    private record Rank(ItemStack icon, String name, String description) {
    }

    // label: what its ranks are called (Ranks, Sects).
    private record Faction(String name, int colour, ItemStack icon, String info, String label, List<Rank> ranks) {
        int pages() {
            return 1 + (ranks.size() + RANKS_PER_PAGE - 1) / RANKS_PER_PAGE; // the info page, then the ranks
        }
    }

    private List<Faction> factions;
    @Nullable
    private Faction faction; // null = the contents spread
    private int spread;      // a faction's ranks go 6 per spread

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

    @Override
    protected void init() {
        if (factions == null) {
            factions = factions(client.world.getRegistryManager());
        }
        if (faction != null) {
            arrows(() -> show(spread > 0 ? faction : null, spread - 1), (spread + 1) * 2 < faction.pages() ? () -> show(faction, spread + 1) : null);
        }
    }

    private void show(@Nullable Faction faction, int spread) {
        this.faction = faction;
        this.spread = Math.max(0, spread);
        clearAndInit();
    }

    @Override
    protected void drawPages(DrawContext context, int leftPage, int rightPage, int y, int mouseX, int mouseY) {
        if (faction == null) {
            header(context, title, leftPage, y);
            paragraph(context, Text.literal(INTRO), leftPage, y + 24, INK);
            header(context, Text.literal("Factions"), rightPage, y);
            int row = y + 24;
            for (Faction choice : factions) {
                link(context, rightPage, row, choice.icon(), Text.literal(choice.name()), choice.colour(), mouseX, mouseY, () -> show(choice, 0));
                row += 22;
            }
            return;
        }
        page(context, spread * 2, leftPage, y);
        page(context, spread * 2 + 1, rightPage, y);
    }

    // Page 0 is about the faction, the rest list its ranks.
    private void page(DrawContext context, int page, int x, int y) {
        if (page == 0) {
            header(context, Text.literal(faction.name()), x, y);
            paragraph(context, Text.literal(faction.info()), x, y + 24, INK);
            return;
        }
        List<Rank> all = faction.ranks();
        int from = (page - 1) * RANKS_PER_PAGE;
        if (from < all.size()) {
            header(context, Text.literal(faction.label()), x, y);
            ranks(context, all.subList(from, Math.min(all.size(), from + RANKS_PER_PAGE)), x, y + 24);
        }
    }

    private void ranks(DrawContext context, List<Rank> ranks, int x, int y) {
        for (Rank rank : ranks) {
            context.drawItem(rank.icon(), x, y);
            line(context, Text.literal(rank.name()).formatted(Formatting.BOLD), x + 20, y + 4, TEXT_WIDTH - 20, faction.colour());
            y = paragraph(context, Text.literal(rank.description()), x, y + 19, INK) + 7;
        }
    }

    private static List<Faction> factions(RegistryWrapper.WrapperLookup registries) {
        ItemStack blue = banner(registries, ScoutParties.ILLUSIONER_BANNER);
        ItemStack skull = banner(registries, ScoutParties.SKULL_BANNER);
        return List.of(
                new Faction("Alexnoseder's Army", RED, banner(registries, GENERAL_BANNER), RED_INFO, "Ranks", List.of(
                        new Rank(new ItemStack(Items.IRON_AXE), "Soldier", "Lowest rank in Alexnoseder's forces."),
                        new Rank(banner(registries, ScoutParties.STRIPED_BANNER), "Officer", "Controls 4 illagers, has improved strength and health."),
                        new Rank(skull.copy(), "Commander", "Controls 2 officers and a ravager."),
                        new Rank(banner(registries, IllagossaBoss.AIR_RIDERS_BANNER), "Air Riders", "Soldiers of Alexnoseder's air division."),
                        new Rank(banner(registries, GENERAL_BANNER), "General", "For Alexnoseder only."))),
                new Faction("Illusioner's Cult", BLUE, blue, BLUE_INFO, "Ranks", List.of(
                        new Rank(PotionContentsComponent.createStack(Items.POTION, Potions.WATER), "Soldier", "Lowest rank in the Illusioner's cult."),
                        new Rank(new ItemStack(Items.BONE), "Handler", "Handles 4 wolves."),
                        new Rank(new ItemStack(Items.CHAINMAIL_HELMET), "Stray", "Undead archer summoned by a Conjurer."),
                        new Rank(new ItemStack(Items.SADDLE), "Commander", "Commands scout parties and rides a ravager."),
                        new Rank(blue.copy(), "Conjurer", "Uses ancient magic to cast attacks and summon minions."),
                        new Rank(new ItemStack(Items.ICE), "Illusioner's Pupil", "A young evoker, tutored by the Illusioner."),
                        new Rank(blue.copy(), "Warlock", "The Illusioner themself."))),
                new Faction("Nature's Followers", GREEN, banner(registries, GREEN_BANNER), GREEN_INFO, "Sects", List.of(
                        new Rank(new ItemStack(Items.GLOW_BERRIES), "Glowers", "Harnesses the glow of the berries."),
                        new Rank(new ItemStack(Items.COPPER_INGOT), "Copper Creatures", "Mobs who previously praised the utility of copper, now cursed by its degrading effects."))));
    }

    private static ItemStack banner(RegistryWrapper.WrapperLookup registries, String json) {
        return ItemStack.CODEC.parse(registries.getOps(JsonOps.INSTANCE), JsonParser.parseString(json)).result().orElse(new ItemStack(Items.WHITE_BANNER));
    }
}
