package fourfootnothing.structuresexpanded.client.screen;

import fourfootnothing.structuresexpanded.settings.StructureSettings.EntityAmount;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.WorldCreator;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.world.GameRules;

// "Structures Expanded Settings" opened from Create World > More, in three tabs. Values are saved into the new world's game rules.
public class StructuresSettingsScreen extends Screen {

    private enum Tab { WORLDGEN, FLORA, OPTIMISATION }

    private static final int WIDTH = 240;
    private static final int TOP = 72; // first row of buttons
    private final Screen parent;
    private final WorldCreator creator;
    private Tab tab = Tab.WORLDGEN;
    private boolean customWorldgen;
    private boolean naturalGrass;
    private boolean treeVariants;
    private boolean sparseLeaves;
    private boolean customPlants;
    private EntityAmount amount;
    private boolean paintings;
    private boolean itemFrames;
    private boolean armorStands;
    private int spawnChunks;
    private boolean fastSearch;
    private int locatorResults;

    public StructuresSettingsScreen(Screen parent, WorldCreator creator) {
        super(Text.translatable("structuresexpanded.settings.title"));
        this.parent = parent;
        this.creator = creator;
        GameRules rules = creator.getGameRules();
        this.customWorldgen = rules.getBoolean(StructureSettings.CUSTOM_WORLDGEN);
        this.naturalGrass = rules.getBoolean(StructureSettings.NATURAL_GRASS);
        this.treeVariants = rules.getBoolean(StructureSettings.TREE_VARIANTS);
        this.sparseLeaves = rules.getBoolean(StructureSettings.SPARSE_LEAVES);
        this.customPlants = rules.getBoolean(StructureSettings.CUSTOM_PLANTS);
        this.amount = rules.get(StructureSettings.ENTITY_AMOUNT).get();
        this.paintings = rules.getBoolean(StructureSettings.PAINTINGS);
        this.itemFrames = rules.getBoolean(StructureSettings.ITEM_FRAMES);
        this.armorStands = rules.getBoolean(StructureSettings.ARMOR_STANDS);
        this.spawnChunks = rules.getInt(GameRules.SPAWN_CHUNK_RADIUS); // a bigger value set in Game Rules shows as is and cycles on to 0
        this.fastSearch = rules.getBoolean(StructureSettings.FAST_SEARCH);
        this.locatorResults = rules.getInt(StructureSettings.LOCATOR_RESULTS);
    }

    @Override
    protected void init() {
        int x = (width - WIDTH) / 2;
        int half = (WIDTH - 4) / 2;
        int tabWidth = (WIDTH - 8) / 3;
        for (Tab t : Tab.values()) {
            ButtonWidget button = ButtonWidget.builder(Text.translatable("structuresexpanded.settings.tab." + t.name().toLowerCase()), b -> {
                tab = t;
                clearAndInit();
            }).dimensions(x + t.ordinal() * (tabWidth + 4), 30, tabWidth, 20).build();
            button.active = t != tab; // the open tab is greyed out
            addDrawableChild(button);
        }
        switch (tab) {
            case WORLDGEN -> {
                // Grass and trees only count while Custom World Generation is on.
                CyclingButtonWidget<Boolean> grass = CyclingButtonWidget.onOffBuilder(naturalGrass).tooltip(value -> Tooltip.of(Text.translatable("structuresexpanded.settings.natural_grass.tooltip")))
                        .build(x, TOP + 24, half, 20, Text.translatable("structuresexpanded.settings.natural_grass"), (button, value) -> naturalGrass = value);
                CyclingButtonWidget<Boolean> trees = CyclingButtonWidget.onOffBuilder(treeVariants).tooltip(value -> Tooltip.of(Text.translatable("structuresexpanded.settings.tree_variants.tooltip")))
                        .build(x + WIDTH - half, TOP + 24, half, 20, Text.translatable("structuresexpanded.settings.tree_variants"), (button, value) -> treeVariants = value);
                grass.active = trees.active = customWorldgen;
                addDrawableChild(CyclingButtonWidget.onOffBuilder(customWorldgen).tooltip(value -> Tooltip.of(Text.translatable("structuresexpanded.settings.custom_worldgen.tooltip")))
                        .build(x, TOP, WIDTH, 20, Text.translatable("structuresexpanded.settings.custom_worldgen"), (button, value) -> grass.active = trees.active = customWorldgen = value));
                addDrawableChild(grass);
                addDrawableChild(trees);
                addDrawableChild(CyclingButtonWidget.onOffBuilder(sparseLeaves).tooltip(value -> Tooltip.of(Text.translatable("structuresexpanded.settings.sparse_leaves.tooltip")))
                        .build(x, TOP + 48, WIDTH, 20, Text.translatable("structuresexpanded.settings.sparse_leaves"), (button, value) -> sparseLeaves = value));
            }
            case FLORA -> addDrawableChild(CyclingButtonWidget.onOffBuilder(customPlants).tooltip(value -> Tooltip.of(Text.translatable("structuresexpanded.settings.custom_plants.tooltip")))
                    .build(x, TOP, WIDTH, 20, Text.translatable("structuresexpanded.settings.custom_plants"), (button, value) -> customPlants = value));
            case OPTIMISATION -> {
                addDrawableChild(CyclingButtonWidget.builder(EntityAmount::text).values(EntityAmount.values()).initially(amount)
                        .tooltip(value -> Tooltip.of(Text.translatable("structuresexpanded.settings.entity_amount.tooltip")))
                        .build(x, TOP, WIDTH, 20, Text.translatable("structuresexpanded.settings.entity_amount"), (button, value) -> amount = value));
                addDrawableChild(CyclingButtonWidget.onOffBuilder(paintings)
                        .build(x, TOP + 24, half, 20, Text.translatable("structuresexpanded.settings.paintings"), (button, value) -> paintings = value));
                addDrawableChild(CyclingButtonWidget.onOffBuilder(itemFrames).tooltip(value -> Tooltip.of(Text.translatable("structuresexpanded.settings.item_frames.tooltip")))
                        .build(x + WIDTH - half, TOP + 24, half, 20, Text.translatable("structuresexpanded.settings.item_frames"), (button, value) -> itemFrames = value));
                addDrawableChild(CyclingButtonWidget.onOffBuilder(armorStands)
                        .build(x, TOP + 48, half, 20, Text.translatable("structuresexpanded.settings.armor_stands"), (button, value) -> armorStands = value));
                addDrawableChild(CyclingButtonWidget.<Integer>builder(value -> value == 0 ? ScreenTexts.OFF : Text.literal(String.valueOf(value))).values(0, 1, 2).initially(spawnChunks)
                        .tooltip(value -> Tooltip.of(Text.translatable("structuresexpanded.settings.spawn_chunks.tooltip")))
                        .build(x + WIDTH - half, TOP + 48, half, 20, Text.translatable("structuresexpanded.settings.spawn_chunks"), (button, value) -> spawnChunks = value));
                addDrawableChild(CyclingButtonWidget.onOffBuilder(fastSearch).tooltip(value -> Tooltip.of(Text.translatable("structuresexpanded.settings.fast_search.tooltip")))
                        .build(x, TOP + 72, half, 20, Text.translatable("structuresexpanded.settings.fast_search"), (button, value) -> fastSearch = value));
                addDrawableChild(CyclingButtonWidget.<Integer>builder(value -> Text.literal(String.valueOf(value))).values(1, 2, 3).initially(locatorResults)
                        .tooltip(value -> Tooltip.of(Text.translatable("structuresexpanded.settings.locator_results.tooltip")))
                        .build(x + WIDTH - half, TOP + 72, half, 20, Text.translatable("structuresexpanded.settings.locator_results"), (button, value) -> locatorResults = value));
            }
        }
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, button -> save()).dimensions(width / 2 - 155, height - 28, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(ScreenTexts.CANCEL, button -> close()).dimensions(width / 2 + 5, height - 28, 150, 20).build());
    }

    private void save() {
        GameRules rules = creator.getGameRules();
        rules.get(StructureSettings.CUSTOM_WORLDGEN).set(customWorldgen, null);
        rules.get(StructureSettings.NATURAL_GRASS).set(naturalGrass, null);
        rules.get(StructureSettings.TREE_VARIANTS).set(treeVariants, null);
        rules.get(StructureSettings.SPARSE_LEAVES).set(sparseLeaves, null);
        rules.get(StructureSettings.CUSTOM_PLANTS).set(customPlants, null);
        rules.get(StructureSettings.ENTITY_AMOUNT).set(amount, null);
        rules.get(StructureSettings.PAINTINGS).set(paintings, null);
        rules.get(StructureSettings.ITEM_FRAMES).set(itemFrames, null);
        rules.get(StructureSettings.ARMOR_STANDS).set(armorStands, null);
        rules.get(GameRules.SPAWN_CHUNK_RADIUS).set(spawnChunks, null);
        rules.get(StructureSettings.FAST_SEARCH).set(fastSearch, null);
        rules.get(StructureSettings.LOCATOR_RESULTS).set(locatorResults, null);
        creator.setGameRules(rules);
        close();
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 15, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.translatable("structuresexpanded.settings.note." + tab.name().toLowerCase()), width / 2, TOP - 14, 0xFFA0A0A0);
    }
}
