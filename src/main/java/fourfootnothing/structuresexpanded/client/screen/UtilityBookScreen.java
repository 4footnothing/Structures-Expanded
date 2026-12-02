package fourfootnothing.structuresexpanded.client.screen;

import fourfootnothing.structuresexpanded.item.SmithingUpgrade;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.StructureBossDrops;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaLoot;
import fourfootnothing.structuresexpanded.boss.copperca.DegradationArrows;
import fourfootnothing.structuresexpanded.boss.golem.GolemBoss;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterBoss;
import fourfootnothing.structuresexpanded.boss.motherspider.MotherSpiderBoss;
import fourfootnothing.structuresexpanded.boss.withered.WitheredBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.enchant.Featherweight;
import fourfootnothing.structuresexpanded.enchant.Fertiliser;
import fourfootnothing.structuresexpanded.enchant.Fireball;
import fourfootnothing.structuresexpanded.enchant.NoGravity;
import fourfootnothing.structuresexpanded.enchant.Takeoff;
import fourfootnothing.structuresexpanded.enchant.QuickChargeBooks;
import fourfootnothing.structuresexpanded.enchant.ShieldEnchants;
import fourfootnothing.structuresexpanded.enchant.Hasty;
import fourfootnothing.structuresexpanded.enchant.HeavyBlow;
import fourfootnothing.structuresexpanded.enchant.StripMiner;
import fourfootnothing.structuresexpanded.enchant.Leap;
import fourfootnothing.structuresexpanded.enchant.LevelFiveBooks;
import fourfootnothing.structuresexpanded.enchant.LoggerEnchant;
import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.enchant.Replant;
import fourfootnothing.structuresexpanded.item.UtilityBook;
import fourfootnothing.structuresexpanded.potion.ModPotions;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

// The Book of Utility (layout from GuideBookScreen). Contents spread: title + intro, then Crafting / Brewery / Drops / Item Info. Crafting lists
// the kinds of custom recipes; a kind shows one recipe a page (3x3 grid read from the recipe file in the mod jar, tag ingredients cycle
// each second, hover for tooltips) or an anvil combination, then the advancement that unlocks it (read from its file). Brewery: each
// potion's brewing steps. Drops: what each boss / special mob drops (boss loot from StructureBossDrops / CoppercaLoot, the Glow Berry
// Followers' read from their loot table). Item Info: where special items, potions and enchanted books come from and what they do
// (UtilityBookInfo). New recipes: add a page in kinds(), new potions in brews(), new drops in drops(), new items in UtilityBookInfo.
public class UtilityBookScreen extends GuideBookScreen {

    private static final int SLOT = 18, GAP = 12; // a slot, and the room for "+" / "->" between slots
    private static final int SLOT_DARK = 0xFF373737, SLOT_LIGHT = 0xFFFFFFFF, SLOT_FILL = 0xFF8B8B8B; // vanilla slot colours
    private static final String INTRO = "Every recipe and brew Structures Expanded adds, what drops them, and what each special item does. "
            + "A locked recipe can't be crafted, and a locked potion won't brew, until you have that advancement.";
    private static final String KINDS_INFO = "Choose a kind of item. Each page shows a recipe or an anvil combination, "
            + "and what unlocks it. Hover over an item to see what it is.";
    private static final String ITEM_INFO = "Choose a kind of item. Each page shows where it comes from and what it does. Hover over an item to see it.";
    private static final String OUT_AND_ABOUT = "outpost/enter_outpost";
    private static final String SPARSE_NOTE = "Place one on a sparse block of the same kind to turn it back into full leaves.";

    // One page: a 3x3 grid + result, or rows of first + second -> made (anvil / brewing stand), or item rows with a line of text
    // (drops), an optional note, what unlocks it, labelled facts (Item Info: where it comes from, what it goes on).
    private record Page(Text title, List<List<ItemStack>> grid, ItemStack result, List<Step> steps, List<Row> rows, @Nullable String note, List<String> advancements, List<Text> facts) {
        Page(Text title, List<List<ItemStack>> grid, ItemStack result, List<Step> steps, @Nullable String note, List<String> advancements) {
            this(title, grid, result, steps, List.of(), note, advancements);
        }

        Page(Text title, List<List<ItemStack>> grid, ItemStack result, List<Step> steps, List<Row> rows, @Nullable String note, List<String> advancements) {
            this(title, grid, result, steps, rows, note, advancements, List.of());
        }

        ItemStack icon() {
            return result.isEmpty() && !rows.isEmpty() ? rows.getFirst().stacks().getFirst() : result;
        }
    }

    // An item (cycling through 'stacks') with a line of text beside it; sideBySide: all of them in one row of slots, no text (an item's forms).
    private record Row(List<ItemStack> stacks, Text text, boolean sideBySide) {
        Row(List<ItemStack> stacks, Text text) {
            this(stacks, text, false);
        }
    }

    // advancement: shown on one line under the row (anvil levels that each need their own).
    private record Step(ItemStack first, ItemStack second, ItemStack made, @Nullable String advancement) {
        Step(ItemStack first, ItemStack second, ItemStack made) {
            this(first, second, made, null);
        }
    }

    private record Kind(String name, List<Page> pages) {
    }

    private enum Section {CRAFTING, BREWERY, DROPS, ITEM_INFO}

    private static final int ROWS_PER_PAGE = 6;

    @Nullable
    private Section section; // null = the contents spread
    @Nullable
    private Kind kind;       // crafting / item info: null = the list of kinds
    private int spread;
    private List<Kind> kinds;
    private List<Page> brews;
    private List<Page> drops;
    private List<Kind> itemInfo;
    private final Map<String, Text[]> advancementText = new HashMap<>(); // path -> title, description
    @Nullable
    private ItemStack hovered;

    public UtilityBookScreen() {
        super(Text.translatable("item.structuresexpanded.book_of_utility"));
    }

    // Client side: using the book opens this screen.
    public static void register() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClient() && player.getStackInHand(hand).isOf(UtilityBook.ITEM)) {
                MinecraftClient.getInstance().setScreen(new UtilityBookScreen());
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });
    }

    @Override
    protected void init() {
        if (kinds == null) {
            RegistryWrapper.WrapperLookup registries = client.world.getRegistryManager();
            kinds = kinds(registries);
            brews = brews();
            drops = drops(registries);
            itemInfo = List.of(infoKind("Special Items", UtilityBookInfo.specialItems(registries)), infoKind("Potions", UtilityBookInfo.potions(registries)),
                    infoKind("Enchanted Books", UtilityBookInfo.enchantedBooks(registries)));
        }
        List<Page> pages = pages();
        if (section == null) {
            return;
        }
        if (pages == null) {
            arrows(() -> show(null, null, 0), null);
            return;
        }
        Runnable back = spread > 0 ? () -> show(section, kind, spread - 1) : () -> show(kind != null ? section : null, null, 0);
        arrows(back, (spread + 1) * 2 < pages.size() ? () -> show(section, kind, spread + 1) : null);
    }

    @Nullable
    private List<Page> pages() {
        return section == Section.BREWERY ? brews : section == Section.DROPS ? drops : kind == null ? null : kind.pages();
    }

    private void show(@Nullable Section section, @Nullable Kind kind, int spread) {
        this.section = section;
        this.kind = kind;
        this.spread = Math.max(0, spread);
        clearAndInit();
    }

    @Override
    protected void drawPages(DrawContext context, int leftPage, int rightPage, int y, int mouseX, int mouseY) {
        hovered = null;
        List<Page> pages = pages();
        if (section == null) {
            header(context, title, leftPage, y);
            paragraph(context, Text.literal(INTRO), leftPage, y + 24, INK);
            header(context, Text.literal("Contents"), rightPage, y);
            link(context, rightPage, y + 24, new ItemStack(Items.CRAFTING_TABLE), Text.literal("Crafting"), TITLE, mouseX, mouseY, () -> show(Section.CRAFTING, null, 0));
            link(context, rightPage, y + 46, new ItemStack(Items.BREWING_STAND), Text.literal("Brewery"), TITLE, mouseX, mouseY, () -> show(Section.BREWERY, null, 0));
            link(context, rightPage, y + 68, new ItemStack(Items.BUNDLE), Text.literal("Drops"), TITLE, mouseX, mouseY, () -> show(Section.DROPS, null, 0));
            link(context, rightPage, y + 90, new ItemStack(Items.NAME_TAG), Text.literal("Item Info"), TITLE, mouseX, mouseY, () -> show(Section.ITEM_INFO, null, 0));
        } else if (pages == null) {
            boolean crafting = section == Section.CRAFTING;
            header(context, Text.literal(crafting ? "Crafting" : "Item Info"), leftPage, y);
            int row = y + 24;
            for (Kind choice : crafting ? kinds : itemInfo) {
                link(context, leftPage, row, choice.pages().getFirst().icon(), Text.literal(choice.name()), TITLE, mouseX, mouseY, () -> show(section, choice, 0));
                row += 22;
            }
            paragraph(context, Text.literal(crafting ? KINDS_INFO : ITEM_INFO), rightPage, y + 24, INK);
        } else {
            for (int side = 0; side < 2 && spread * 2 + side < pages.size(); side++) {
                page(context, pages.get(spread * 2 + side), side == 0 ? leftPage : rightPage, y, mouseX, mouseY);
            }
        }
        if (hovered != null) {
            context.drawItemTooltip(textRenderer, hovered, mouseX, mouseY);
        }
    }

    private void page(DrawContext context, Page page, int x, int y, int mouseX, int mouseY) {
        header(context, page.title(), x, y);
        int at = y + 22;
        if (!page.grid().isEmpty()) {
            int gridX = x + (TEXT_WIDTH - 4 * SLOT - GAP) / 2;
            for (int i = 0; i < page.grid().size(); i++) {
                slot(context, cycle(page.grid().get(i)), gridX + i % 3 * SLOT, at + i / 3 * SLOT, mouseX, mouseY);
            }
            sign(context, "->", gridX + 3 * SLOT, at + SLOT);
            slot(context, page.result(), gridX + 3 * SLOT + GAP, at + SLOT, mouseX, mouseY);
            at += 3 * SLOT + 6;
        }
        for (Step step : page.steps()) {
            int stepX = x + (TEXT_WIDTH - 3 * SLOT - 2 * GAP) / 2;
            slot(context, step.first(), stepX, at, mouseX, mouseY);
            sign(context, "+", stepX + SLOT, at);
            slot(context, step.second(), stepX + SLOT + GAP, at, mouseX, mouseY);
            sign(context, "->", stepX + 2 * SLOT + GAP, at);
            slot(context, step.made(), stepX + 2 * (SLOT + GAP), at, mouseX, mouseY);
            at += SLOT + 2;
            if (step.advancement() != null) {
                Text[] text = advancement(step.advancement());
                line(context, Text.empty().append(text[0].copy().formatted(Formatting.BOLD)).append(": ").append(text[1]), x, at, TEXT_WIDTH, INK, SMALL);
                at += 9;
            }
        }
        for (Row row : page.rows()) {
            if (row.sideBySide()) {
                int rowX = x + (TEXT_WIDTH - row.stacks().size() * SLOT) / 2;
                for (int i = 0; i < row.stacks().size(); i++) {
                    slot(context, row.stacks().get(i), rowX + i * SLOT, at, mouseX, mouseY);
                }
            } else {
                slot(context, cycle(row.stacks()), x, at, mouseX, mouseY);
                line(context, row.text(), x + SLOT + 4, at + 6, TEXT_WIDTH - SLOT - 4, INK, SMALL);
            }
            at += SLOT + 1;
        }
        at += 4;
        for (Text fact : page.facts()) {
            at = paragraph(context, fact, x, at, INK) + 3;
        }
        if (page.note() != null) {
            at = paragraph(context, Text.literal(page.note()), x, at, INK) + 4;
        }
        if (page.advancements().isEmpty()) {
            if (page.rows().isEmpty() && page.steps().stream().allMatch(step -> step.advancement() == null)) {
                paragraph(context, Text.literal("No advancement needed."), x, at, FAINT);
            }
            return;
        }
        at = paragraph(context, Text.literal("Unlocked by:"), x, at, FAINT) + 1;
        for (String path : page.advancements()) {
            Text[] text = advancement(path);
            at = paragraph(context, text[0].copy().formatted(Formatting.BOLD), x, at, INK);
            at = paragraph(context, text[1], x, at, FAINT) + 3;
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

    // "+" or "->" centred in the gap after a slot.
    private void sign(DrawContext context, String sign, int x, int y) {
        context.drawText(textRenderer, sign, x + (GAP - textRenderer.getWidth(sign)) / 2 + 1, y + 5, INK, false);
    }

    private static ItemStack cycle(List<ItemStack> choices) {
        return choices.isEmpty() ? ItemStack.EMPTY : choices.get((int) (Util.getMeasuringTimeMs() / 1000 % choices.size()));
    }

    private Text[] advancement(String path) {
        return advancementText.computeIfAbsent(path, key -> {
            JsonObject display = read("advancement/" + key).getAsJsonObject("display");
            return display == null ? new Text[]{Text.literal(key), Text.empty()} : new Text[]{text(display.get("title")), text(display.get("description"))};
        });
    }

    private static Text text(@Nullable JsonElement json) {
        if (json == null || !json.isJsonObject()) {
            return Text.empty();
        }
        JsonObject object = json.getAsJsonObject();
        return object.has("translate") ? Text.translatable(object.get("translate").getAsString()) : Text.literal(object.has("text") ? object.get("text").getAsString() : "");
    }

    private static List<Kind> kinds(RegistryWrapper.WrapperLookup registries) {
        List<String> logger = List.of("collection/logging_co", "collection/deforestation", "collection/no_more_trees");
        List<String> hasty = List.of("mining/drilling_machine", "mining/excavator", "mining/tunnel_borer");
        return List.of(
                new Kind("Locator Books", List.of(
                        recipe(registries, "copper_temple_locator", "monument/enter_copper_temple"), recipe(registries, "witches_tree_locator", OUT_AND_ABOUT),
                        recipe(registries, "husks_hold_locator", OUT_AND_ABOUT), recipe(registries, "villager_compound_locator", OUT_AND_ABOUT),
                        recipe(registries, "mushroom_house_locator", OUT_AND_ABOUT), recipe(registries, "nether_cage_locator", OUT_AND_ABOUT),
                        recipe(registries, "skeleton_skull_locator", OUT_AND_ABOUT), recipe(registries, "illager_camp_locator", "scout/defensive_win"),
                        recipe(registries, "ice_spire_locator", "monument/enter_ice_spire"))),
                new Kind("Enchanted Books", List.of(
                        recipe(registries, "logger_book", "collection/logger"),
                        levels(registries, "Logger II - IV", LoggerEnchant.KEY, 4, logger),
                        recipe(registries, "hasty_book", "mining/miner"),
                        levels(registries, "Hasty II - IV", Hasty.KEY, 4, hasty),
                        recipe(registries, "heavy_blow_book", "combat/servant"),
                        levels(registries, "Heavy Blow II - IV", HeavyBlow.KEY, 4, List.of("combat/squire", "combat/knight", "combat/unnoble_knight")),
                        levels(registries, "Strip Miner II", StripMiner.KEY, 2, null),
                        recipe(registries, "rocketry_book", "explorer/mile_high_club"),
                        new Page(Text.literal("Depth Strider IV"), List.of(), ItemStack.EMPTY,
                                List.of(new Step(book(registries, Enchantments.DEPTH_STRIDER, 3), book(registries, Enchantments.DEPTH_STRIDER, 3),
                                        book(registries, Enchantments.DEPTH_STRIDER, 4))),
                                "Combine two Depth Strider III books on an anvil.", List.of("explorer/olympic_swimmer")),
                        new Page(Text.literal("Quick Charge V"), List.of(), ItemStack.EMPTY,
                                List.of(new Step(book(registries, Enchantments.QUICK_CHARGE, QuickChargeBooks.DROPPED), book(registries, Enchantments.QUICK_CHARGE, QuickChargeBooks.DROPPED),
                                        book(registries, Enchantments.QUICK_CHARGE, QuickChargeBooks.MAX))),
                                "Combine two Quick Charge IV books on an anvil.", List.of()),
                        new Page(Text.literal("Projectile Protection V"), List.of(), ItemStack.EMPTY,
                                List.of(new Step(book(registries, Enchantments.PROJECTILE_PROTECTION, 4), book(registries, Enchantments.PROJECTILE_PROTECTION, 4),
                                        book(registries, Enchantments.PROJECTILE_PROTECTION, LevelFiveBooks.LEVEL))),
                                "Combine two Projectile Protection IV books on an anvil. A level 30 enchanting table sometimes gives V too.", List.of()),
                        new Page(Text.literal("Feather Falling V"), List.of(), ItemStack.EMPTY,
                                List.of(new Step(book(registries, Enchantments.FEATHER_FALLING, 4), book(registries, Enchantments.FEATHER_FALLING, 4),
                                        book(registries, Enchantments.FEATHER_FALLING, LevelFiveBooks.LEVEL))),
                                "Combine two Feather Falling IV books on an anvil. A level 30 enchanting table sometimes gives V too.", List.of()),
                        levels(registries, "Fireball II - III", Fireball.KEY, 3, null),
                        recipe(registries, "fertiliser_book", "outpost/natures_gift_witches_tree"),
                        levels(registries, "Fertilizer II - IV", Fertiliser.KEY, 4, null),
                        recipe(registries, "replant_book", null),
                        levels(registries, "Replant II - III", Replant.KEY, 3, null),
                        recipe(registries, "leap_book", null),
                        levels(registries, "Leap II - III", Leap.KEY, 3, null),
                        recipe(registries, "random_tip_book", null),
                        recipe(registries, "no_gravity_book", null))),
                new Kind("Items", List.of(
                        recipe(registries, "totem_of_undying", "other/unlock_totem_recipe"), recipe(registries, "enchanted_golden_apple", "other/e_gap"),
                        recipe(registries, "boosted_carrot", "explorer/giddy_up"),
                        recipe(registries, "enderman_pearl", "explorer/teleporter"), recipe(registries, "insomniac", "other/late_nights"),
                        recipe(registries, "iceolite_block", null),
                        recipe(registries, "iceolite_block_uncrafting", null),
                        recipe(registries, "freezing_arrow", null),
                        recipe(registries, "iceolite_upgrade_smithing_template", null),
                        new Page(Text.literal("Iceolite Upgrade"), List.of(), ItemStack.EMPTY, List.of(), List.of(
                                new Row(List.of(new ItemStack(SmithingUpgrade.ICEOLITE.item)), Text.literal("Iceolite Upgrade")),
                                new Row(List.of(new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.IRON_HELMET), new ItemStack(Items.NETHERITE_LEGGINGS),
                                        new ItemStack(Items.LEATHER_BOOTS), new ItemStack(Items.ELYTRA)), Text.literal("Any armour piece or elytra")),
                                new Row(List.of(new ItemStack(ModBlocks.HARDENED_ICEOLITE)), Text.literal("Hardened Iceolite"))),
                                "In a smithing table: the piece gets +1 Armor Toughness, once. A diamond piece keeps it when upgraded to netherite.", List.of()),
                        recipe(registries, "cerami_upgrade_smithing_template", null),
                        new Page(Text.literal("Cerami Upgrade"), List.of(), ItemStack.EMPTY, List.of(), List.of(
                                new Row(List.of(new ItemStack(SmithingUpgrade.CERAMI.item)), Text.literal("Cerami Upgrade")),
                                new Row(List.of(new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.NETHERITE_AXE),
                                        new ItemStack(Items.STONE_SHOVEL), new ItemStack(Items.MACE)), Text.literal("Any tool, sword or mace")),
                                new Row(List.of(new ItemStack(ModBlocks.CERAMI)), Text.literal("Cerami"))),
                                "In a smithing table: the item gets +0.2 Attack Speed, once. A diamond one keeps it when upgraded to netherite.", List.of()),
                        recipe(registries, "cerami_upgrade_2_smithing_template", null),
                        new Page(Text.literal("Cerami Upgrade II"), List.of(), ItemStack.EMPTY, List.of(), List.of(
                                new Row(List.of(new ItemStack(SmithingUpgrade.CERAMI_2.item)), Text.literal("Cerami Upgrade II")),
                                new Row(List.of(new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.MACE)), Text.literal("A Cerami Upgraded tool, sword or mace")),
                                new Row(List.of(new ItemStack(ModBlocks.CERAMI)), Text.literal("Cerami"))),
                                "In a smithing table: another +0.2 Attack Speed, once, only on an item with the Cerami Upgrade.", List.of()),
                        recipe(registries, "iridium_upgrade_smithing_template", null),
                        new Page(Text.literal("Iridium Upgrade"), List.of(), ItemStack.EMPTY, List.of(), List.of(
                                new Row(List.of(new ItemStack(SmithingUpgrade.IRIDIUM.item)), Text.literal("Iridium Upgrade")),
                                new Row(List.of(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.DIAMOND_AXE), new ItemStack(Items.MACE), new ItemStack(Items.TRIDENT)), Text.literal("A sword, axe, mace or trident")),
                                new Row(List.of(new ItemStack(ModBlocks.IRIDIUM)), Text.literal("Iridium"))),
                                "In a smithing table: the item gets +1 Life Steal, once (your hits with it heal you 10% of their damage). A diamond one keeps it when upgraded to netherite.", List.of()),
                        recipe(registries, "iridium_upgrade_2_smithing_template", null),
                        new Page(Text.literal("Iridium Upgrade II"), List.of(), ItemStack.EMPTY, List.of(), List.of(
                                new Row(List.of(new ItemStack(SmithingUpgrade.IRIDIUM_2.item)), Text.literal("Iridium Upgrade II")),
                                new Row(List.of(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.DIAMOND_AXE), new ItemStack(Items.MACE), new ItemStack(Items.TRIDENT)), Text.literal("An Iridium Upgraded weapon")),
                                new Row(List.of(new ItemStack(ModBlocks.IRIDIUM)), Text.literal("Iridium"))),
                                "In a smithing table: another +1 Life Steal, once, only on an item with the Iridium Upgrade.", List.of()),
                        recipe(registries, "cerami_bricks", null), recipe(registries, "cerami_brick_stairs", null),
                        recipe(registries, "cerami_brick_slab", null), recipe(registries, "cerami_brick_wall", null),
                        recipe(registries, "mosscerna_wood", null), recipe(registries, "stripped_mosscerna_wood", null),
                        recipe(registries, "mosscerna_planks", null), recipe(registries, "mosscerna_stairs", null), recipe(registries, "mosscerna_slab", null),
                        recipe(registries, "mosscerna_fence", null), recipe(registries, "mosscerna_fence_gate", null),
                        recipe(registries, "mosscerna_door", null), recipe(registries, "mosscerna_trapdoor", null), recipe(registries, "mosscerna_button", null))),
                new Kind("Flora", Stream.concat(Stream.of(
                        recipe(registries, "gray_dye_from_spanish_moss", null),
                        recipe(registries, "red_dye_from_waratah", null), recipe(registries, "red_dye_from_lycoris", null),
                        recipe(registries, "yellow_dye_from_yellow_bulb_grass", null), recipe(registries, "yellow_dye_from_yellow_grass", null),
                        recipe(registries, "yellow_dye_from_lomandra", null), recipe(registries, "orange_dye_from_orange_weeds", null), recipe(registries, "orange_dye_from_orange_mycena", null),
                        recipe(registries, "blue_dye_from_blue_weeds", null), recipe(registries, "blue_dye_from_blue_mycena", null), recipe(registries, "pink_dye_from_pink_grass", null), recipe(registries, "pink_dye_from_pink_mycena", null),
                        recipe(registries, "pink_dye_from_pink_leptospermum", null), recipe(registries, "pink_dye_from_bougainvillea", null),
                        recipe(registries, "white_dye_from_white_leptospermum", null),
                        recipe(registries, "white_dye_from_water_lily", null), recipe(registries, "brown_dye_from_ficinia", null), recipe(registries, "brown_dye_from_brown_mycena", null),
                        noted(recipe(registries, "suspicious_stew_from_mycena", null), "Glowing for 2 minutes and Poison for 10 seconds."),
                        recipe(registries, "purple_dye_from_eichhornia", null)), sparseLeaves(registries)).toList()),
                new Kind("Guide Books", List.of(
                        recipe(registries, "book_of_illagers", "faction/factions"), recipe(registries, "book_of_utility", null),
                        recipe(registries, "book_of_structures", null))));
    }

    // One page per kind of sparse leaves, in id order.
    private static Stream<Page> sparseLeaves(RegistryWrapper.WrapperLookup registries) {
        return ModBlocks.SPARSE_LEAVES.values().stream().map(block -> Registries.BLOCK.getId(block).getPath()).sorted().map(id -> noted(recipe(registries, id, null), SPARSE_NOTE));
    }

    private static Page noted(Page page, String note) {
        return new Page(page.title(), page.grid(), page.result(), page.steps(), note, page.advancements());
    }

    // A book's higher levels: two equal books make the next level on an anvil (each once its advancement is done, if 'advancements'
    // is given: one per level from II up).
    private static Page levels(RegistryWrapper.WrapperLookup registries, String title, RegistryKey<Enchantment> enchantment, int max, @Nullable List<String> advancements) {
        List<Step> steps = new ArrayList<>();
        for (int level = 1; level < max; level++) {
            steps.add(new Step(book(registries, enchantment, level), book(registries, enchantment, level), book(registries, enchantment, level + 1),
                    advancements == null ? null : advancements.get(level - 1)));
        }
        return new Page(Text.literal(title), List.of(), ItemStack.EMPTY, steps, advancements == null ? "Two books of the same level make the next on an anvil."
                : "Two books of the same level make the next on an anvil, once you have the advancement under it.", List.of());
    }

    private static List<Page> brews() {
        return List.of(
                brew(ModPotions.COPPER_CURE, null, null, step(Potions.AWKWARD, Items.RAW_COPPER, ModPotions.COPPER_CURE),
                        step(ModPotions.COPPER_CURE, Items.COPPER_INGOT, ModPotions.LONG_COPPER_CURE), step(ModPotions.LONG_COPPER_CURE, Items.COPPER_BLOCK, ModPotions.LONGER_COPPER_CURE)),
                brew(ModPotions.HEATED_UP, null, null, step(Potions.AWKWARD, Items.MAGMA_CREAM, Potions.FIRE_RESISTANCE),
                        step(Potions.FIRE_RESISTANCE, Items.MAGMA_CREAM, ModPotions.HEATED_UP), step(ModPotions.HEATED_UP, Items.BLAZE_POWDER, ModPotions.LONG_HEATED_UP),
                        step(ModPotions.LONG_HEATED_UP, Items.BLAZE_ROD, ModPotions.LONGER_HEATED_UP)),
                brew(ModPotions.GOLDEN_TOUCH, "Splash potions and tipped arrows last a tenth as long.", null, step(Potions.AWKWARD, Items.GHAST_TEAR, Potions.REGENERATION),
                        step(Potions.REGENERATION, Items.GOLD_NUGGET, ModPotions.GOLDEN_TOUCH), step(ModPotions.GOLDEN_TOUCH, Items.GOLD_INGOT, ModPotions.LONG_GOLDEN_TOUCH),
                        step(ModPotions.LONG_GOLDEN_TOUCH, Items.GOLD_BLOCK, ModPotions.LONGER_GOLDEN_TOUCH)),
                brew(ModPotions.EVERLASTING_SPEED, "Speed I until you die (milk doesn't clear it).", "explorer/ultra_marathon",
                        step(Potions.AWKWARD, Items.SUGAR, Potions.SWIFTNESS), step(Potions.SWIFTNESS, Items.REDSTONE, Potions.LONG_SWIFTNESS),
                        new Step(potion(Potions.LONG_SWIFTNESS), potion(Potions.STRONG_SWIFTNESS), potion(ModPotions.EVERLASTING_SPEED))),
                brew(ModPotions.ROWER, "Boats you row go 1.5x as fast, until you die (milk doesn't clear it).", "explorer/row_row_row_your_boat",
                        step(Potions.AWKWARD, Items.SUGAR, Potions.SWIFTNESS), step(Potions.SWIFTNESS, Items.GLOWSTONE_DUST, Potions.STRONG_SWIFTNESS),
                        step(Potions.STRONG_SWIFTNESS, Items.WATER_BUCKET, ModPotions.ROWER)),
                brew(ModPotions.EVERLASTING_SPEED_2, "Speed II until you die (milk doesn't clear it).", "explorer/i_could_walk_500_miles",
                        step(ModPotions.EVERLASTING_SPEED, Items.SUGAR, ModPotions.EVERLASTING_SPEED_2)),
                brew(ModPotions.ROWER_2, "Boats you row go 5x as fast, until you die (milk doesn't clear it).", "explorer/rowing_across_the_channel",
                        step(ModPotions.ROWER, Items.DIAMOND_SHOVEL, ModPotions.ROWER_2)),
                brew(ModPotions.ICE_WALKER, "Applies Frost Walker: water under and round you freezes.", null,
                        step(Potions.WATER, Items.REDSTONE, Potions.MUNDANE), step(Potions.MUNDANE, ModBlocks.ICEOLITE, ModPotions.ICE_WALKER),
                        step(ModPotions.ICE_WALKER, ModBlocks.HARDENED_ICEOLITE, ModPotions.LONG_ICE_WALKER)),
                new Page(Text.literal(potion(ModPotions.NEGOTIATOR).getName().getString()), List.of(), potion(ModPotions.NEGOTIATOR), List.of(),
                        List.of(new Row(List.of(potion(ModPotions.NEGOTIATOR)), Text.literal("Tradable from wandering trader."))), null, List.of()));
    }

    private static final String LOOTING = " Each Looting level adds the chance again.", LOOTING_COUNT = " Looting: +0-1 a level.";

    private static List<Page> drops(RegistryWrapper.WrapperLookup registries) {
        List<Page> pages = new ArrayList<>(rowPages("Copperca", Stream.concat(bossRows(CoppercaLoot.shown()).stream(), lootRows(registries, "copperca").stream()).toList(),
                "On top of a skeleton's drops, every kill."));
        pages.addAll(rowPages("Copper Skeleton", List.of(new Row(List.of(DegradationArrows.arrow(10, 1)), Text.literal("Degradation Arrow (0:10): 1-2, 25%")),
                new Row(List.of(DegradationArrows.arrow(30, 1)), Text.literal("Degradation Arrow (0:30): 8%"))), "Summoned by Copperca, killed by a player."));
        for (String[] boss : new String[][]{{"Golem", GolemBoss.TAG}, {"Alexnoseder The Great", IllagerCampBosses.ALEXNOSEDER_TAG},
                {"Raverphalas", IllagerCampBosses.RAVERPHALAS_TAG}, {"Pigticus", NetherCageBosses.PIGTICUS_TAG}, {"Illusioner's Pupil", PupilBoss.TAG},
                {"Lancaster", LancasterBoss.TAG}, {"Illagossa", IllagossaBoss.TAG}, {"The Withered", WitheredBoss.TAG}, {"The Illusioner", IllusionerBoss.TAG}, {"Mother Spider", MotherSpiderBoss.TAG}}) {
            pages.addAll(rowPages(boss[0], bossRows(StructureBossDrops.shown(registries, boss[1])), "Dropped on every kill."));
        }
        pages.addAll(rowPages("Glow Berry Follower", lootRows(registries, "entities/natures_followers_glow_berry"), "The zombies of the glow berry house."));
        pages.addAll(rowPages("Apple Follower", lootRows(registries, "entities/natures_followers_apple"), "The zombies of the apple house."));
        for (String pickaxe : new String[]{"Wooden", "Stone", "Iron", "Golden", "Diamond"}) {
            pages.addAll(rowPages(pickaxe + " Miner Zombie", lootRows(registries, "entities/cave_zombie_" + pickaxe.toLowerCase()),
                    "Miner zombies with a " + pickaxe.toLowerCase() + " pickaxe, at y 0 and below. Pickaxe and book: killed by a player."));
        }
        pages.addAll(rowPages("TNT Miner Zombie", lootRows(registries, "entities/tnt_miner_zombie"),
                "About 1 for every 7 miner zombies. Light the TNT on its back (flint and steel from behind, burning arrow, Fire Aspect) to blow it up."));
        pages.addAll(rowPages("Mineshaft Zombie", lootRows(registries, "entities/mineshaft_zombie"),
                "Gold armoured zombies in mineshafts. Armour and sword drop like vanilla gear: 8.5% a piece. Their hits give Golden Touch."));
        pages.addAll(rowPages("Mineshaft Skeleton", lootRows(registries, "entities/mineshaft_skeleton"),
                "Gold armoured skeletons in mineshafts. Armour drops like vanilla gear: 8.5% a piece. Their hits give Golden Touch."));
        pages.addAll(rowPages("Pillager", List.of(new Row(List.of(book(registries, NoGravity.KEY, 1)), Text.literal("No Gravity: 2%")),
                new Row(List.of(book(registries, Enchantments.QUICK_CHARGE, QuickChargeBooks.DROPPED)), Text.literal("Quick Charge IV: 20%"))),
                "Killed by a player. Quick Charge IV only from a pillager riding a ravager." + LOOTING));
        pages.addAll(rowPages("Skeleton", List.of(new Row(List.of(book(registries, NoGravity.KEY, 1)), Text.literal("No Gravity: 0.5%"))),
                "Killed by a player. Not strays, bogged or wither skeletons." + LOOTING));
        pages.addAll(rowPages("Witch", List.of(new Row(List.of(book(registries, Fertiliser.KEY, 1)), Text.literal("Fertilizer I: 1-3")),
                new Row(List.of(book(registries, ShieldEnchants.POISON, 1)), Text.literal("Poison: 2%"))),
                "Fertilizer: witches killed inside the Witches Tree." + LOOTING_COUNT + " Poison: any witch killed by a player." + LOOTING));
        pages.addAll(rowPages("Bogged", List.of(new Row(List.of(book(registries, ShieldEnchants.POISON, 1)), Text.literal("Poison: 1%"))),
                "Killed by a player." + LOOTING));
        pages.addAll(rowPages("Phantom", List.of(new Row(List.of(book(registries, Takeoff.KEY, 1)), Text.literal("Takeoff: 5%"))),
                "Killed by a player." + LOOTING));
        pages.addAll(rowPages("Ghast", List.of(new Row(List.of(book(registries, Fireball.KEY, 1)), Text.literal("Fireball: 1%"))),
                "Killed by a player." + LOOTING));
        pages.addAll(rowPages("Husk", List.of(new Row(List.of(new ItemStack(ModBlocks.CERAMI)), Text.literal("Cerami: 0-2"))),
                "Any husk, red husks too." + LOOTING_COUNT));
        pages.addAll(rowPages("Red Husk", Stream.concat(lootRows(registries, "entities/red_husk").stream(),
                Stream.of(new Row(List.of(new ItemStack(ModBlocks.CERAMI)), Text.literal("Cerami: 0-2")))).toList(),
                "Husks of the red desert caves, under the badlands."));
        pages.addAll(rowPages("Scout Evoker", List.of(new Row(List.of(book(registries, Featherweight.KEY, 1)), Text.literal("Featherweight: 1"))),
                "The evoker of an Illusioner's scout party."));
        return pages;
    }

    // A kind of Item Info: one page per item, its icon in a slot (hover for the tooltip), a set's pieces or an item's forms side by side.
    private static Kind infoKind(String name, List<UtilityBookInfo.Info> items) {
        return new Kind(name, items.stream().map(item -> new Page(Text.literal(item.name()), List.of(), ItemStack.EMPTY, List.of(),
                List.of(new Row(item.icons(), Text.empty(), item.icons().size() > 1)), item.does(), List.of(), facts(item))).toList());
    }

    private static List<Text> facts(UtilityBookInfo.Info item) {
        return item.goesOn() == null ? List.of(fact("From", item.from())) : List.of(fact("From", item.from()), fact("Goes on", item.goesOn()), fact("Not with", item.notWith()));
    }

    private static Text fact(String label, String value) {
        return Text.empty().append(Text.literal(label + ": ").formatted(Formatting.BOLD)).append(value);
    }

    // Rows split over as many pages as they need, the note on the last, which keeps only as many rows as leave room for it.
    private static List<Page> rowPages(String title, List<Row> rows, String note) {
        int noteHeight = (int) Math.ceil(MinecraftClient.getInstance().textRenderer.wrapLines(Text.literal(note), (int) (TEXT_WIDTH / SMALL)).size() * 10 * SMALL);
        int lastRows = Math.max(0, (TEXT_HEIGHT - 26 - noteHeight) / (SLOT + 1)); // rows start 22 down, 4 more before the note
        List<Page> pages = new ArrayList<>();
        int from = 0;
        while (rows.size() - from > lastRows) {
            int left = rows.size() - from, take = left <= ROWS_PER_PAGE + lastRows ? left - lastRows : ROWS_PER_PAGE;
            pages.add(rowPage(title, pages.size(), rows.subList(from, from + take), null));
            from += take;
        }
        pages.add(rowPage(title, pages.size(), rows.subList(from, rows.size()), note));
        return pages;
    }

    private static Page rowPage(String title, int index, List<Row> rows, @Nullable String note) {
        return new Page(Text.literal(index == 0 ? title : title + " (" + (index + 1) + ")"), List.of(), ItemStack.EMPTY, List.of(), rows, note, List.of());
    }

    private static List<Row> bossRows(List<StructureBossDrops.Shown> shown) {
        return shown.stream().map(drop -> new Row(List.of(drop.stack()), Text.literal(name(drop.stack()).getString() + ": "
                + (drop.chance() < 1 ? new DecimalFormat("0.#").format(drop.chance() * 100) + "%"
                : drop.min() == 0 && drop.max() == 1 ? "50%" : drop.min() == drop.max() ? String.valueOf(drop.min()) : drop.min() + "-" + drop.max())))).toList();
    }

    // One row per pool of a loot table: its item(s), how many and how likely (random chance conditions, empty entries, a 0-1 count); a single item
    // that may drop shows only its chance.
    private static List<Row> lootRows(RegistryWrapper.WrapperLookup registries, String table) {
        List<Row> rows = new ArrayList<>();
        JsonObject json = read("loot_table/" + table);
        if (!json.has("pools")) {
            return rows;
        }
        for (JsonElement poolJson : json.getAsJsonArray("pools")) {
            JsonObject pool = poolJson.getAsJsonObject();
            List<JsonElement> all = pool.getAsJsonArray("entries").asList();
            List<JsonElement> entries = all.stream().filter(entry -> entry.getAsJsonObject().has("name")).toList(); // not minecraft:empty
            if (entries.isEmpty()) {
                continue;
            }
            List<ItemStack> stacks = entries.stream().map(entry -> lootStack(registries, entry.getAsJsonObject())).toList();
            double chance = entries.stream().mapToDouble(UtilityBookScreen::weight).sum() / all.stream().mapToDouble(UtilityBookScreen::weight).sum();
            for (JsonElement conditionJson : pool.has("conditions") ? pool.getAsJsonArray("conditions").asList() : List.<JsonElement>of()) {
                JsonObject condition = conditionJson.getAsJsonObject();
                switch (condition.get("condition").getAsString()) {
                    case "minecraft:random_chance" -> chance *= condition.get("chance").getAsDouble();
                    case "minecraft:random_chance_with_enchanted_bonus" -> chance *= condition.get("unenchanted_chance").getAsDouble(); // without Looting
                    default -> {
                    }
                }
            }
            String count = lootCount(entries.getFirst().getAsJsonObject());
            if (count.equals("0-1")) {
                chance /= 2;
                count = "";
            }
            String what = entries.size() > 1 ? "One of " + entries.size() : name(stacks.getFirst()).getString();
            String percent = chance < 1 ? new DecimalFormat("0.#").format(chance * 100) + "%" : "";
            String amount = String.join(", ", Stream.of(count.equals("1") && !percent.isEmpty() ? "" : count, percent).filter(part -> !part.isEmpty()).toList());
            rows.add(new Row(stacks, Text.literal(what + ": " + (amount.isEmpty() ? "1" : amount))));
        }
        return rows;
    }

    // A loot entry's item with what its set_enchantments / set_components functions give it.
    private static ItemStack lootStack(RegistryWrapper.WrapperLookup registries, JsonObject entry) {
        String id = entry.get("name").getAsString();
        JsonObject components = new JsonObject();
        for (JsonElement functionJson : entry.has("functions") ? entry.getAsJsonArray("functions").asList() : List.<JsonElement>of()) {
            JsonObject function = functionJson.getAsJsonObject();
            switch (function.get("function").getAsString()) {
                case "minecraft:set_enchantments" -> {
                    boolean book = id.equals("minecraft:book");
                    id = book ? "minecraft:enchanted_book" : id;
                    components.add(book ? "minecraft:stored_enchantments" : "minecraft:enchantments", function.get("enchantments"));
                }
                case "minecraft:set_components" -> function.getAsJsonObject("components").entrySet().forEach(component -> components.add(component.getKey(), component.getValue()));
                default -> {
                }
            }
        }
        JsonObject stack = new JsonObject();
        stack.addProperty("id", id);
        stack.add("components", components);
        return stack(registries, stack);
    }

    // A loot table's item by id, as that entry makes it (empty if it has none).
    static ItemStack lootItem(RegistryWrapper.WrapperLookup registries, String table, String id) {
        for (JsonElement pool : read("loot_table/" + table).getAsJsonArray("pools")) {
            for (JsonElement entry : pool.getAsJsonObject().getAsJsonArray("entries")) {
                if (entry.getAsJsonObject().has("name") && entry.getAsJsonObject().get("name").getAsString().equals(id)) {
                    return lootStack(registries, entry.getAsJsonObject());
                }
            }
        }
        return ItemStack.EMPTY;
    }

    // set_count as "n" or "min-max" ("" without one, i.e. 1).
    private static double weight(JsonElement entry) {
        return entry.getAsJsonObject().has("weight") ? entry.getAsJsonObject().get("weight").getAsDouble() : 1;
    }

    private static String lootCount(JsonObject entry) {
        for (JsonElement functionJson : entry.has("functions") ? entry.getAsJsonArray("functions").asList() : List.<JsonElement>of()) {
            JsonObject function = functionJson.getAsJsonObject();
            if (function.get("function").getAsString().equals("minecraft:set_count")) {
                JsonElement count = function.get("count");
                return count.isJsonPrimitive() ? count.getAsString() : count.getAsJsonObject().get("min").getAsInt() + "-" + count.getAsJsonObject().get("max").getAsInt();
            }
        }
        return "";
    }

    private static Page brew(RegistryEntry<Potion> potion, @Nullable String note, @Nullable String advancement, Step... steps) {
        return new Page(Text.literal(potion(potion).getName().getString()), List.of(), potion(potion), List.of(steps), note,
                advancement == null ? List.of() : List.of(advancement));
    }

    private static Step step(RegistryEntry<Potion> from, net.minecraft.item.Item ingredient, RegistryEntry<Potion> to) {
        return new Step(potion(from), new ItemStack(ingredient), potion(to));
    }

    static ItemStack potion(RegistryEntry<Potion> potion) {
        return PotionContentsComponent.createStack(Items.POTION, potion);
    }

    static ItemStack book(RegistryWrapper.WrapperLookup registries, RegistryKey<Enchantment> enchantment, int level) {
        return LevelFiveBooks.book(registries, enchantment, level);
    }

    // A crafting recipe from the mod's recipe file; advancement = what unlocks it (null = nothing).
    private static Page recipe(RegistryWrapper.WrapperLookup registries, String id, @Nullable String advancement) {
        JsonObject json = read("recipe/" + id);
        ItemStack result = json.has("result") ? stack(registries, json.get("result")) : ItemStack.EMPTY;
        List<List<ItemStack>> grid = new ArrayList<>(Collections.nCopies(9, List.of()));
        if (json.has("pattern")) {
            JsonObject key = json.getAsJsonObject("key");
            List<JsonElement> rows = json.getAsJsonArray("pattern").asList();
            for (int row = 0; row < Math.min(3, rows.size()); row++) {
                String line = rows.get(row).getAsString();
                for (int column = 0; column < Math.min(3, line.length()); column++) {
                    JsonElement ingredient = key.get(String.valueOf(line.charAt(column)));
                    if (ingredient != null) {
                        grid.set(row * 3 + column, ingredient(registries, ingredient));
                    }
                }
            }
        } else if (json.has("ingredients")) {
            List<JsonElement> ingredients = json.getAsJsonArray("ingredients").asList();
            for (int i = 0; i < Math.min(9, ingredients.size()); i++) {
                grid.set(i, ingredient(registries, ingredients.get(i)));
            }
        }
        return new Page(name(result), grid, result, List.of(), null, advancement == null ? List.of() : List.of(advancement));
    }

    // What a recipe makes, as its file says.
    static ItemStack recipeResult(RegistryWrapper.WrapperLookup registries, String id) {
        return recipe(registries, id, null).result();
    }

    // An enchanted book is called after its enchantment; colours dropped so the title stays readable on the page.
    private static Text name(ItemStack stack) {
        ItemEnchantmentsComponent stored = stack.getOrDefault(DataComponentTypes.STORED_ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
        Text name = stored.getEnchantmentEntries().stream().findFirst().map(entry -> Enchantment.getName(entry.getKey(), entry.getIntValue())).orElse(stack.getName());
        return Text.literal(name.getString());
    }

    // An ingredient's choices: an item id, a #tag, a list of those, or a Fabric components ingredient (base + components).
    private static List<ItemStack> ingredient(RegistryWrapper.WrapperLookup registries, JsonElement json) {
        if (json.isJsonArray()) {
            return json.getAsJsonArray().asList().stream().flatMap(choice -> ingredient(registries, choice).stream()).toList();
        }
        if (json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject(), stack = new JsonObject();
            stack.add("id", object.get("base"));
            if (object.has("components")) {
                stack.add("components", object.get("components"));
            }
            return List.of(stack(registries, stack));
        }
        String id = json.getAsString();
        if (id.startsWith("#")) {
            TagKey<net.minecraft.item.Item> tag = TagKey.of(RegistryKeys.ITEM, Identifier.of(id.substring(1)));
            return StreamSupport.stream(Registries.ITEM.iterateEntries(tag).spliterator(), false).map(ItemStack::new).toList();
        }
        return List.of(new ItemStack(Registries.ITEM.get(Identifier.of(id))));
    }

    static ItemStack stack(RegistryWrapper.WrapperLookup registries, JsonElement json) {
        return ItemStack.CODEC.parse(registries.getOps(JsonOps.INSTANCE), json).result().orElse(ItemStack.EMPTY);
    }

    // A file from the mod's data folder (path without .json); empty if it's missing.
    static JsonObject read(String path) {
        String file = "/data/" + Structuresexpanded.MOD_ID + "/" + path + ".json";
        try (InputStream in = UtilityBookScreen.class.getResourceAsStream(file)) {
            if (in != null) {
                return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
        } catch (Exception e) {
            Structuresexpanded.LOGGER.error("Can't read {}", file, e);
            return new JsonObject();
        }
        Structuresexpanded.LOGGER.error("Missing {}", file);
        return new JsonObject();
    }
}
