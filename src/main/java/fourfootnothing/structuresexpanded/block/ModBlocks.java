package fourfootnothing.structuresexpanded.block;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.fabricmc.fabric.api.registry.StrippableBlockRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSetType;
import net.minecraft.block.Blocks;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.WoodType;
import net.minecraft.block.BushBlock;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.block.FlowerBlock;
import net.minecraft.block.FlowerPotBlock;
import net.minecraft.block.GlowLichenBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.WallBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.ShortPlantBlock;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.item.TallBlockItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.intprovider.UniformIntProvider;

import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class ModBlocks {

    private static final RegistryKey<Block> ICEOLITE_ORE_KEY = RegistryKey.of(
            RegistryKeys.BLOCK, Identifier.of("structuresexpanded", "iceolite_ore")
    );
    private static final RegistryKey<net.minecraft.item.Item> ICEOLITE_ORE_ITEM_KEY = RegistryKey.of(
            RegistryKeys.ITEM, Identifier.of("structuresexpanded", "iceolite_ore")
    );
    private static final RegistryKey<net.minecraft.item.Item> HARDENED_ICEOLITE_KEY = RegistryKey.of(
            RegistryKeys.ITEM, Identifier.of("structuresexpanded", "hardened_iceolite")
    );
    private static final RegistryKey<net.minecraft.item.Item> ICEOLITE_KEY = RegistryKey.of(
            RegistryKeys.ITEM, Identifier.of("structuresexpanded", "iceolite")
    );

    public static final Block ICEOLITE_ORE = new ExperienceDroppingBlock(
            UniformIntProvider.create(0, 1),
            AbstractBlock.Settings.create()
                    .registryKey(ICEOLITE_ORE_KEY)
                    .strength(3.0f, 3.0f)
                    .requiresTool()
    );

    private static final RegistryKey<Block> ICEOLITE_BLOCK_KEY = RegistryKey.of(
            RegistryKeys.BLOCK, Identifier.of("structuresexpanded", "iceolite_block")
    );
    private static final RegistryKey<Item> ICEOLITE_BLOCK_ITEM_KEY = RegistryKey.of(
            RegistryKeys.ITEM, Identifier.of("structuresexpanded", "iceolite_block")
    );

    public static final Block ICEOLITE_BLOCK = new Block(
            AbstractBlock.Settings.create()
                    .registryKey(ICEOLITE_BLOCK_KEY)
                    .strength(5.0f, 6.0f)
                    .requiresTool()
    );

    public static final Item HARDENED_ICEOLITE = new Item(new Item.Settings().registryKey(HARDENED_ICEOLITE_KEY));
    public static final Item ICEOLITE = new Item(new Item.Settings().registryKey(ICEOLITE_KEY)
            .trimMaterial(RegistryKey.of(RegistryKeys.TRIM_MATERIAL, Identifier.of("structuresexpanded", "iceolite")))); // data/structuresexpanded/trim_material/iceolite

    // Cerami: desert sandstone ore (any pickaxe, mines like sandstone), its shard is an armour trim material (data/structuresexpanded/trim_material/cerami).
    public static final Block CERAMI_ORE = registerPlant("cerami_ore", Block::new, AbstractBlock.Settings.copy(Blocks.SANDSTONE));
    // Iridium: warm humid biomes, y -30..30, clumps of 1-3 (stone / deepslate kind by the rock); mines like diamond ore. The Iridium Upgrade takes one.
    public static final Block IRIDIUM_ORE = registerPlant("iridium_ore", settings -> new ExperienceDroppingBlock(UniformIntProvider.create(3, 7), settings),
            AbstractBlock.Settings.copy(Blocks.DIAMOND_ORE));
    public static final Block DEEPSLATE_IRIDIUM_ORE = registerPlant("deepslate_iridium_ore", settings -> new ExperienceDroppingBlock(UniformIntProvider.create(3, 7), settings),
            AbstractBlock.Settings.copy(Blocks.DEEPSLATE_DIAMOND_ORE));
    private static final RegistryKey<Item> IRIDIUM_KEY = RegistryKey.of(RegistryKeys.ITEM, Identifier.of("structuresexpanded", "iridium"));
    public static final Item IRIDIUM = Registry.register(Registries.ITEM, IRIDIUM_KEY, new Item(new Item.Settings().registryKey(IRIDIUM_KEY)
            .trimMaterial(RegistryKey.of(RegistryKeys.TRIM_MATERIAL, Identifier.of("structuresexpanded", "iridium"))))); // data/structuresexpanded/trim_material/iridium
    private static final RegistryKey<Item> CERAMI_KEY = RegistryKey.of(RegistryKeys.ITEM, Identifier.of("structuresexpanded", "cerami"));
    public static final Item CERAMI = Registry.register(Registries.ITEM, CERAMI_KEY, new Item(new Item.Settings().registryKey(CERAMI_KEY)
            .trimMaterial(RegistryKey.of(RegistryKeys.TRIM_MATERIAL, Identifier.of("structuresexpanded", "cerami")))));

    // Swamp plants (same settings as vanilla short grass / tall grass).
    public static final Block YELLOW_GRASS = registerPlant("yellow_grass", SwampGrassBlock::new, plantSettings().replaceable().offset(AbstractBlock.OffsetType.XYZ));
    public static final Block PINK_GRASS = registerPlant("pink_grass", SwampGrassBlock::new, plantSettings().replaceable().offset(AbstractBlock.OffsetType.XYZ));
    public static final Block CATTAIL = registerPlant("cattail", CattailBlock::new, plantSettings().offset(AbstractBlock.OffsetType.XZ));
    public static final Block FICINIA = registerPlant("ficinia", SwampGrassBlock::new, plantSettings().replaceable().offset(AbstractBlock.OffsetType.XYZ));
    public static final Block SPARGANIUM = registerPlant("sparganium", TallPlantBlock::new, plantSettings().offset(AbstractBlock.OffsetType.XZ));
    // River banks: vanilla short grass in everything but looks (bone meal grows it into tall grass).
    public static final Block SWORD_GRASS = registerPlant("sword_grass", ShortPlantBlock::new, plantSettings().replaceable().offset(AbstractBlock.OffsetType.XYZ));
    // Forest plants (no biome tint).
    public static final Block LOMANDRA = registerPlant("lomandra", TallPlantBlock::new, plantSettings().offset(AbstractBlock.OffsetType.XZ));
    public static final Block DICKSONIA = registerPlant("dicksonia", TallPlantBlock::new, plantSettings().offset(AbstractBlock.OffsetType.XZ));
    // Weeds: blue = wheat-style "#" model, biome-tinted stems + glowing petals (snowy biomes), orange = glowing orange tips (birch forests).
    public static final Block BLUE_WEEDS = registerPlant("blue_weeds", SwampGrassBlock::new, plantSettings().replaceable().offset(AbstractBlock.OffsetType.XZ));
    public static final Block ORANGE_WEEDS = registerPlant("orange_weeds", SwampGrassBlock::new, plantSettings().replaceable().offset(AbstractBlock.OffsetType.XYZ));
    public static final Block YELLOW_BULB_GRASS = registerPlant("yellow_bulb_grass", SwampGrassBlock::new, plantSettings().replaceable().offset(AbstractBlock.OffsetType.XYZ));
    // Leptospermum (tea tree): short-grass style, biome-tinted leaves, white / pink flowers untinted.
    public static final Block GREEN_LEPTOSPERMUM = registerPlant("green_leptospermum", SwampGrassBlock::new, plantSettings().replaceable().offset(AbstractBlock.OffsetType.XYZ));
    public static final Block WHITE_LEPTOSPERMUM = registerPlant("white_leptospermum", SwampGrassBlock::new, plantSettings().replaceable().offset(AbstractBlock.OffsetType.XYZ));
    public static final Block PINK_LEPTOSPERMUM = registerPlant("pink_leptospermum", SwampGrassBlock::new, plantSettings().replaceable().offset(AbstractBlock.OffsetType.XYZ));
    // Three-block grass at the heart of the biggest plains grass patches (bone meal on tall grass grows it).
    public static final Block THICK_GRASS = registerPlant("thick_grass", ThickGrassBlock::new, plantSettings().replaceable().offset(AbstractBlock.OffsetType.XZ));
    // Two-block dry grass at the heart of desert dry grass patches.
    public static final Block THICK_DRY_GRASS = registerPlant("thick_dry_grass", ThickDryGrassBlock::new, plantSettings().mapColor(MapColor.PALE_YELLOW).replaceable().offset(AbstractBlock.OffsetType.XZ));
    // Flower like a poppy; suspicious stew gives Fire Resistance (waratahs regrow after bushfires).
    public static final Block WARATAH = registerPlant("waratah", settings -> new FlowerBlock(StatusEffects.FIRE_RESISTANCE, 4.0F, settings), plantSettings().mapColor(MapColor.RED).offset(AbstractBlock.OffsetType.XZ));
    public static final Block POTTED_WARATAH = registerBlock("potted_waratah", settings -> new FlowerPotBlock(WARATAH, settings), Blocks.createFlowerPotSettings());
    // Flowers that only grow on lily pads (the block is pad + flower, the item is placed onto a lily pad).
    public static final Block EICHHORNIA = registerPlant("eichhornia", LilyPadFlowerBlock::new, AbstractBlock.Settings.copy(Blocks.LILY_PAD), LilyPadFlowerItem::new);
    public static final Block WATER_LILY = registerPlant("water_lily", LilyPadFlowerBlock::new, AbstractBlock.Settings.copy(Blocks.LILY_PAD), LilyPadFlowerItem::new);
    public static final Block LYCORIS = registerPlant("lycoris", LilyPadFlowerBlock::new, AbstractBlock.Settings.copy(Blocks.LILY_PAD), LilyPadFlowerItem::new);
    public static final Block LILY_PAD_BUNCH = registerPlant("lily_pad_bunch", LilyPadBunchBlock::new, AbstractBlock.Settings.copy(Blocks.LILY_PAD), LilyPadBunchItem::new);
    // Stem hanging under worldgen lily pads (no item).
    public static final Block LILY_PAD_STEM = registerBlock("lily_pad_stem", LilyPadStemBlock::new, AbstractBlock.Settings.create().mapColor(MapColor.WATER_BLUE)
            .replaceable().noCollision().breakInstantly().sounds(BlockSoundGroup.WET_GRASS).pistonBehavior(PistonBehavior.DESTROY));
    // Upward vine: tip + the part below it, which has no item of its own.
    public static final Block BOUGAINVILLEA = registerPlant("bougainvillea", BougainvilleaBlock::new, bougainvilleaSettings());
    public static final Block BOUGAINVILLEA_PLANT = registerBlock("bougainvillea_plant", BougainvilleaPlantBlock::new, bougainvilleaSettings());
    // Hanging vine: tip + the part above it, which has no item of its own.
    public static final Block SPANISH_MOSS = registerPlant("spanish_moss", SpanishMossBlock::new, spanishMossSettings());
    public static final Block SPANISH_MOSS_PLANT = registerBlock("spanish_moss_plant", SpanishMossPlantBlock::new, spanishMossSettings());
    // Vanilla leaves -> their sparse block.
    public static final Map<Block, Block> SPARSE_LEAVES = Stream.of(Blocks.OAK_LEAVES, Blocks.SPRUCE_LEAVES, Blocks.BIRCH_LEAVES, Blocks.JUNGLE_LEAVES, Blocks.ACACIA_LEAVES, Blocks.CHERRY_LEAVES,
            Blocks.DARK_OAK_LEAVES, Blocks.PALE_OAK_LEAVES, Blocks.MANGROVE_LEAVES, Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES).collect(Collectors.toMap(leaves -> leaves, ModBlocks::sparseLeaves));
    public static final Block BROWN_ANTHRACOPHYLLUM = registerPlant("brown_anthracophyllum", AnthracophyllumBlock::new, plantSettings().mapColor(MapColor.BROWN).sounds(BlockSoundGroup.FUNGUS));
    public static final Block YELLOW_ANTHRACOPHYLLUM = registerPlant("yellow_anthracophyllum", AnthracophyllumBlock::new, plantSettings().mapColor(MapColor.YELLOW).sounds(BlockSoundGroup.FUNGUS));
    // Cave mycena, one a block, off-centre like flowers: blue in four looks with glowing caps (light 4-7), brown and orange glow all over
    // (light 3 / 7), pink only its cap (light 5).
    public static final Block BLUE_MYCENA = registerPlant("blue_mycena", MycenaBlueBlock::new, plantSettings().mapColor(MapColor.BLUE).sounds(BlockSoundGroup.FUNGUS)
            .offset(AbstractBlock.OffsetType.XZ).luminance(state -> 3 + state.get(MycenaBlueBlock.VARIANT)));
    public static final Block BROWN_MYCENA = registerPlant("brown_mycena", MycenaBlock::new, plantSettings().mapColor(MapColor.BROWN).sounds(BlockSoundGroup.FUNGUS)
            .offset(AbstractBlock.OffsetType.XZ).luminance(state -> 3));
    public static final Block ORANGE_MYCENA = registerPlant("orange_mycena", settings -> new MycenaBlock(settings, 13), plantSettings().mapColor(MapColor.ORANGE)
            .sounds(BlockSoundGroup.FUNGUS).offset(AbstractBlock.OffsetType.XZ).luminance(state -> 7));
    public static final Block PINK_MYCENA = registerPlant("pink_mycena", settings -> new MycenaBlock(settings, 8), plantSettings().mapColor(MapColor.PINK)
            .sounds(BlockSoundGroup.FUNGUS).offset(AbstractBlock.OffsetType.XZ).luminance(state -> 5));
    // Cerami bricks (2x2 cerami) and their stairs, slab and wall: like vanilla bricks.
    public static final Block CERAMI_BRICKS = registerPlant("cerami_bricks", Block::new, AbstractBlock.Settings.copy(Blocks.BRICKS).mapColor(MapColor.ORANGE));
    public static final Block CERAMI_BRICK_STAIRS = registerPlant("cerami_brick_stairs", settings -> new StairsBlock(CERAMI_BRICKS.getDefaultState(), settings),
            AbstractBlock.Settings.copy(CERAMI_BRICKS));
    public static final Block CERAMI_BRICK_SLAB = registerPlant("cerami_brick_slab", SlabBlock::new, AbstractBlock.Settings.copy(CERAMI_BRICKS));
    public static final Block CERAMI_BRICK_WALL = registerPlant("cerami_brick_wall", WallBlock::new, AbstractBlock.Settings.copy(CERAMI_BRICKS).solid());
    public static final Block CHISELED_CERAMI_BRICKS = registerPlant("chiseled_cerami_bricks", Block::new, AbstractBlock.Settings.copy(CERAMI_BRICKS));
    // Stairs, slab and wall of vanilla's cracked stone bricks, stairs and wall of smooth stone (its slab is vanilla's).
    public static final Block CRACKED_STONE_BRICK_STAIRS = registerPlant("cracked_stone_brick_stairs", settings -> new StairsBlock(Blocks.CRACKED_STONE_BRICKS.getDefaultState(), settings),
            AbstractBlock.Settings.copy(Blocks.CRACKED_STONE_BRICKS));
    public static final Block CRACKED_STONE_BRICK_SLAB = registerPlant("cracked_stone_brick_slab", SlabBlock::new, AbstractBlock.Settings.copy(Blocks.CRACKED_STONE_BRICKS));
    public static final Block CRACKED_STONE_BRICK_WALL = registerPlant("cracked_stone_brick_wall", WallBlock::new, AbstractBlock.Settings.copy(Blocks.CRACKED_STONE_BRICKS).solid());
    public static final Block SMOOTH_STONE_STAIRS = registerPlant("smooth_stone_stairs", settings -> new StairsBlock(Blocks.SMOOTH_STONE.getDefaultState(), settings),
            AbstractBlock.Settings.copy(Blocks.SMOOTH_STONE));
    public static final Block SMOOTH_STONE_WALL = registerPlant("smooth_stone_wall", WallBlock::new, AbstractBlock.Settings.copy(Blocks.SMOOTH_STONE).solid());
    // Mosscerna wood (tree later): like oak, green inner wood.
    public static final Block MOSSCERNA_LOG = registerPlant("mosscerna_log", PillarBlock::new, AbstractBlock.Settings.copy(Blocks.OAK_LOG).mapColor(MapColor.TERRACOTTA_GREEN));
    public static final Block STRIPPED_MOSSCERNA_LOG = registerPlant("stripped_mosscerna_log", PillarBlock::new,
            AbstractBlock.Settings.copy(Blocks.STRIPPED_OAK_LOG).mapColor(MapColor.GREEN));
    public static final Block MOSSCERNA_WOOD = registerPlant("mosscerna_wood", PillarBlock::new, AbstractBlock.Settings.copy(Blocks.OAK_WOOD).mapColor(MapColor.TERRACOTTA_GREEN)); // bark all round
    public static final Block STRIPPED_MOSSCERNA_WOOD = registerPlant("stripped_mosscerna_wood", PillarBlock::new,
            AbstractBlock.Settings.copy(Blocks.STRIPPED_OAK_WOOD).mapColor(MapColor.GREEN));
    public static final Block MOSSCERNA_PLANKS = registerPlant("mosscerna_planks", Block::new, AbstractBlock.Settings.copy(Blocks.OAK_PLANKS).mapColor(MapColor.GREEN));
    public static final Block MOSSCERNA_STAIRS = registerPlant("mosscerna_stairs", settings -> new StairsBlock(MOSSCERNA_PLANKS.getDefaultState(), settings),
            AbstractBlock.Settings.copy(MOSSCERNA_PLANKS));
    public static final Block MOSSCERNA_SLAB = registerPlant("mosscerna_slab", SlabBlock::new, AbstractBlock.Settings.copy(MOSSCERNA_PLANKS));
    public static final Block MOSSCERNA_FENCE = registerPlant("mosscerna_fence", FenceBlock::new, AbstractBlock.Settings.copy(Blocks.OAK_FENCE).mapColor(MapColor.GREEN));
    public static final Block MOSSCERNA_TRAPDOOR = registerPlant("mosscerna_trapdoor", settings -> new TrapdoorBlock(BlockSetType.OAK, settings),
            AbstractBlock.Settings.copy(Blocks.OAK_TRAPDOOR).mapColor(MapColor.GREEN));
    public static final Block MOSSCERNA_FENCE_GATE = registerPlant("mosscerna_fence_gate", settings -> new FenceGateBlock(WoodType.OAK, settings),
            AbstractBlock.Settings.copy(Blocks.OAK_FENCE_GATE).mapColor(MapColor.GREEN));
    public static final Block MOSSCERNA_DOOR = registerPlant("mosscerna_door", settings -> new DoorBlock(BlockSetType.OAK, settings),
            AbstractBlock.Settings.copy(Blocks.OAK_DOOR).mapColor(MapColor.GREEN), TallBlockItem::new);
    public static final Block MOSSCERNA_BUTTON = registerPlant("mosscerna_button", settings -> new ButtonBlock(BlockSetType.OAK, 30, settings), AbstractBlock.Settings.copy(Blocks.OAK_BUTTON));
    // Moss vines: glow lichen without the glow (any face, spreads with bone meal, shears or silk touch per face).
    public static final Block MOSS_VINES = registerPlant("moss_vines", GlowLichenBlock::new, AbstractBlock.Settings.copy(Blocks.GLOW_LICHEN).luminance(state -> 0)
            .mapColor(MapColor.DARK_GREEN).sounds(BlockSoundGroup.MOSS_BLOCK)); // steps sound like moss (inside_step_sound_blocks)
    // Savanna bush, like the vanilla bush (grass-tinted, shears or silk touch).
    public static final Block BALL_BUSH = registerPlant("ball_bush", BushBlock::new, AbstractBlock.Settings.copy(Blocks.BUSH));
    // Boss arena ice and snow that let light through (ArenaIceBlock); no items, they drop nothing.
    public static final Block ARENA_PACKED_ICE = registerBlock("arena_packed_ice", ArenaIceBlock::new, AbstractBlock.Settings.copy(Blocks.PACKED_ICE).dropsNothing());
    public static final Block ARENA_BLUE_ICE = registerBlock("arena_blue_ice", ArenaIceBlock::new, AbstractBlock.Settings.copy(Blocks.BLUE_ICE).dropsNothing());
    public static final Block ARENA_ICE = registerBlock("arena_ice", ArenaIceBlock::new, AbstractBlock.Settings.copy(Blocks.ICE).dropsNothing());
    public static final Block ARENA_SNOW = registerBlock("arena_snow", ArenaIceBlock::new, AbstractBlock.Settings.copy(Blocks.SNOW_BLOCK).dropsNothing());

    public static void register() {
        Registry.register(Registries.BLOCK, ICEOLITE_ORE_KEY, ICEOLITE_ORE);
        Registry.register(Registries.ITEM, ICEOLITE_ORE_ITEM_KEY,
                new BlockItem(ICEOLITE_ORE, new Item.Settings().registryKey(ICEOLITE_ORE_ITEM_KEY)));

        Registry.register(Registries.BLOCK, ICEOLITE_BLOCK_KEY, ICEOLITE_BLOCK);
        Registry.register(Registries.ITEM, ICEOLITE_BLOCK_ITEM_KEY,
                new BlockItem(ICEOLITE_BLOCK, new Item.Settings().registryKey(ICEOLITE_BLOCK_ITEM_KEY)));

        Registry.register(Registries.ITEM, HARDENED_ICEOLITE_KEY, HARDENED_ICEOLITE);
        Registry.register(Registries.ITEM, ICEOLITE_KEY, ICEOLITE);
        // Iceolite in the creative tabs, next to diamond's.
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(entries -> entries.addAfter(Items.DEEPSLATE_DIAMOND_ORE, ICEOLITE_ORE, CERAMI_ORE, IRIDIUM_ORE, DEEPSLATE_IRIDIUM_ORE));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.BUILDING_BLOCKS).register(entries -> {
            entries.addAfter(Items.DIAMOND_BLOCK, ICEOLITE_BLOCK);
            entries.addAfter(Items.CRACKED_STONE_BRICKS, CRACKED_STONE_BRICK_STAIRS, CRACKED_STONE_BRICK_SLAB, CRACKED_STONE_BRICK_WALL);
            entries.addAfter(Items.SMOOTH_STONE, SMOOTH_STONE_STAIRS);
            entries.addAfter(Items.SMOOTH_STONE_SLAB, SMOOTH_STONE_WALL);
            entries.addAfter(Items.BRICK_WALL, CERAMI_BRICKS, CERAMI_BRICK_STAIRS, CERAMI_BRICK_SLAB, CERAMI_BRICK_WALL, CHISELED_CERAMI_BRICKS);
            entries.addAfter(Items.PALE_OAK_BUTTON, MOSSCERNA_LOG, MOSSCERNA_WOOD, STRIPPED_MOSSCERNA_LOG, STRIPPED_MOSSCERNA_WOOD, MOSSCERNA_PLANKS, MOSSCERNA_STAIRS, MOSSCERNA_SLAB, MOSSCERNA_FENCE, MOSSCERNA_FENCE_GATE,
                    MOSSCERNA_DOOR, MOSSCERNA_TRAPDOOR, MOSSCERNA_BUTTON);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(entries -> entries.addAfter(Items.PALE_OAK_LOG, MOSSCERNA_LOG));
        StrippableBlockRegistry.register(MOSSCERNA_LOG, STRIPPED_MOSSCERNA_LOG);
        StrippableBlockRegistry.register(MOSSCERNA_WOOD, STRIPPED_MOSSCERNA_WOOD);
        for (Block log : new Block[] {MOSSCERNA_LOG, STRIPPED_MOSSCERNA_LOG, MOSSCERNA_WOOD, STRIPPED_MOSSCERNA_WOOD}) FlammableBlockRegistry.getDefaultInstance().add(log, 5, 5); // like oak
        for (Block wood : new Block[] {MOSSCERNA_PLANKS, MOSSCERNA_STAIRS, MOSSCERNA_SLAB, MOSSCERNA_FENCE, MOSSCERNA_FENCE_GATE}) FlammableBlockRegistry.getDefaultInstance().add(wood, 5, 20);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> entries.addAfter(Items.DIAMOND, HARDENED_ICEOLITE, ICEOLITE, CERAMI, IRIDIUM));

        // Plants burn and compost like grass, and show in the Natural Blocks tab after short grass / tall grass / large fern / poppy.
        for (Block plant : new Block[] {YELLOW_GRASS, PINK_GRASS, CATTAIL, FICINIA, SPARGANIUM, LOMANDRA, DICKSONIA, YELLOW_BULB_GRASS, WARATAH, BLUE_WEEDS, ORANGE_WEEDS,
                GREEN_LEPTOSPERMUM, WHITE_LEPTOSPERMUM, PINK_LEPTOSPERMUM, THICK_DRY_GRASS, SWORD_GRASS, THICK_GRASS}) {
            FlammableBlockRegistry.getDefaultInstance().add(plant, 60, 100);
            CompostingChanceRegistry.INSTANCE.add(plant, plant instanceof FlowerBlock ? 0.65F : plant instanceof TallPlantBlock || plant == THICK_GRASS ? 0.5F : 0.3F);
        }
        for (Block flower : new Block[] {EICHHORNIA, WATER_LILY, LYCORIS, LILY_PAD_BUNCH}) {
            CompostingChanceRegistry.INSTANCE.add(flower, 0.65F);
        }
        CompostingChanceRegistry.INSTANCE.add(BOUGAINVILLEA, 0.5F);
        CompostingChanceRegistry.INSTANCE.add(SPANISH_MOSS, 0.3F);
        for (Block leaves : SPARSE_LEAVES.values()) {
            CompostingChanceRegistry.INSTANCE.add(leaves, 0.3F);
            FlammableBlockRegistry.getDefaultInstance().add(leaves, 30, 60); // like leaves
        }
        Registries.BLOCK.addAlias(Identifier.of("structuresexpanded", "anthracophyllum"), Registries.BLOCK.getId(BROWN_ANTHRACOPHYLLUM)); // renamed Nov 8: old worlds keep theirs
        Registries.ITEM.addAlias(Identifier.of("structuresexpanded", "anthracophyllum"), Registries.BLOCK.getId(BROWN_ANTHRACOPHYLLUM));
        for (Block plant : new Block[] {BROWN_ANTHRACOPHYLLUM, YELLOW_ANTHRACOPHYLLUM, GREEN_LEPTOSPERMUM, WHITE_LEPTOSPERMUM, PINK_LEPTOSPERMUM, BLUE_MYCENA, BROWN_MYCENA}) { // renamed Nov 9 to colour_name: old worlds keep theirs
            Identifier id = Registries.BLOCK.getId(plant), old = Identifier.of("structuresexpanded", id.getPath().replaceFirst("^(\\w+?)_(\\w+)$", "$2_$1"));
            Registries.BLOCK.addAlias(old, id);
            Registries.ITEM.addAlias(old, id);
        }
        CompostingChanceRegistry.INSTANCE.add(BROWN_ANTHRACOPHYLLUM, 0.65F);
        CompostingChanceRegistry.INSTANCE.add(YELLOW_ANTHRACOPHYLLUM, 0.65F);
        CompostingChanceRegistry.INSTANCE.add(BALL_BUSH, 0.3F);
        FlammableBlockRegistry.getDefaultInstance().add(BALL_BUSH, 60, 100);
        CompostingChanceRegistry.INSTANCE.add(BLUE_MYCENA, 0.65F);
        CompostingChanceRegistry.INSTANCE.add(BROWN_MYCENA, 0.65F);
        CompostingChanceRegistry.INSTANCE.add(ORANGE_MYCENA, 0.65F);
        CompostingChanceRegistry.INSTANCE.add(PINK_MYCENA, 0.65F);
        CompostingChanceRegistry.INSTANCE.add(MOSS_VINES, 0.3F);
        FlammableBlockRegistry.getDefaultInstance().add(MOSS_VINES, 15, 100); // like glow lichen
        FlammableBlockRegistry.getDefaultInstance().add(SPANISH_MOSS, 15, 100); // like vines
        FlammableBlockRegistry.getDefaultInstance().add(SPANISH_MOSS_PLANT, 15, 100);
        FlammableBlockRegistry.getDefaultInstance().add(BOUGAINVILLEA, 15, 100); // like vines
        FlammableBlockRegistry.getDefaultInstance().add(BOUGAINVILLEA_PLANT, 15, 100);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(entries -> {
            entries.addAfter(Items.SHORT_GRASS, SWORD_GRASS, YELLOW_GRASS, PINK_GRASS, FICINIA, YELLOW_BULB_GRASS, BLUE_WEEDS, ORANGE_WEEDS);
            entries.addAfter(Items.POPPY, WARATAH);
            entries.addAfter(Items.TALL_GRASS, THICK_GRASS, CATTAIL, SPARGANIUM, LOMANDRA);
            entries.addAfter(Items.LARGE_FERN, DICKSONIA);
            entries.addAfter(Items.BUSH, BALL_BUSH, GREEN_LEPTOSPERMUM, WHITE_LEPTOSPERMUM, PINK_LEPTOSPERMUM);
            entries.addAfter(Items.TALL_DRY_GRASS, THICK_DRY_GRASS);
            entries.addAfter(Items.LILY_PAD, LILY_PAD_BUNCH, EICHHORNIA, WATER_LILY, LYCORIS);
            entries.addAfter(Items.GLOW_BERRIES, BOUGAINVILLEA);
            entries.addAfter(Items.PALE_HANGING_MOSS, SPANISH_MOSS);
            SPARSE_LEAVES.forEach((leaves, sparse) -> entries.addAfter(leaves, sparse));
            entries.addAfter(Items.RED_MUSHROOM, BROWN_ANTHRACOPHYLLUM, YELLOW_ANTHRACOPHYLLUM, BLUE_MYCENA, BROWN_MYCENA, ORANGE_MYCENA, PINK_MYCENA);
            entries.addAfter(Items.GLOW_LICHEN, MOSS_VINES);
        });
    }

    private static AbstractBlock.Settings plantSettings() {
        return AbstractBlock.Settings.create().mapColor(MapColor.DARK_GREEN).noCollision().breakInstantly()
                .sounds(BlockSoundGroup.GRASS).burnable().pistonBehavior(PistonBehavior.DESTROY);
    }

    private static AbstractBlock.Settings bougainvilleaSettings() {
        return plantSettings().mapColor(MapColor.PINK).sounds(BlockSoundGroup.CAVE_VINES);
    }

    private static Block sparseLeaves(Block leaves) {
        return registerPlant(Registries.BLOCK.getId(leaves).getPath() + "_sparse", settings -> new SparseLeavesBlock(leaves, settings), AbstractBlock.Settings.create().mapColor(leaves.getDefaultMapColor())
                .strength(0.2F).noCollision().nonOpaque().sounds(BlockSoundGroup.GRASS).burnable().pistonBehavior(PistonBehavior.DESTROY));
    }

    private static AbstractBlock.Settings spanishMossSettings() {
        return plantSettings().mapColor(MapColor.LIGHT_GRAY).sounds(BlockSoundGroup.VINE);
    }

    // Registers a block plus its block item.
    private static Block registerPlant(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
        return registerPlant(name, factory, settings, BlockItem::new);
    }

    private static Block registerPlant(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings,
                                       BiFunction<Block, Item.Settings, Item> itemFactory) {
        Block block = registerBlock(name, factory, settings);
        RegistryKey<Item> itemKey = RegistryKey.of(RegistryKeys.ITEM, Identifier.of("structuresexpanded", name));
        Registry.register(Registries.ITEM, itemKey, itemFactory.apply(block, new Item.Settings().registryKey(itemKey).useBlockPrefixedTranslationKey()));
        return block;
    }

    private static Block registerBlock(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
        RegistryKey<Block> blockKey = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of("structuresexpanded", name));
        return Registry.register(Registries.BLOCK, blockKey, factory.apply(settings.registryKey(blockKey)));
    }
}
