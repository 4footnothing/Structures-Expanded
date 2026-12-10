package fourfootnothing.structuresexpanded.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.foliage.FoliagePlacerType;
import net.minecraft.world.gen.trunk.TrunkPlacerType;

import java.util.List;
import java.util.stream.Stream;

// Plant worldgen: the clump and grass patch feature types, and which biomes get each plant placed feature (data/.../worldgen/placed_feature).
public class ModFeatures {

    public static final PlantClumpFeature PLANT_CLUMP = new PlantClumpFeature();
    public static final GrassPatchFeature GRASS_PATCH = new GrassPatchFeature();
    public static final SettingToggleFeature SETTING_TOGGLE = new SettingToggleFeature();
    public static final LushBushFeature LUSH_BUSH = new LushBushFeature(false), LUSH_JUNGLE_BUSH = new LushBushFeature(true);
    public static final RiverBedFeature RIVER_BED = new RiverBedFeature();
    public static final FrozenRiverIceFeature FROZEN_RIVER_ICE = new FrozenRiverIceFeature();
    public static final LilyPadColonyFeature LILY_PAD_COLONY = new LilyPadColonyFeature();
    public static final SnowDriftFeature SNOW_DRIFT = new SnowDriftFeature();
    public static final SpanishMossFeature SPANISH_MOSS_CLUMP = new SpanishMossFeature();
    public static final MossVinesFeature MOSS_VINES_PATCH = new MossVinesFeature();
    public static final CavePatchFeature CAVE_PATCH = new CavePatchFeature();
    public static final OreClumpFeature ORE_CLUMP = new OreClumpFeature();
    public static final WheatFieldFeature WHEAT_FIELD = new WheatFieldFeature();
    public static final IcePeaksFeature ICE_PEAKS = new IcePeaksFeature();
    public static final MountainRockFeature MOUNTAIN_ROCK = new MountainRockFeature();
    public static final OasisFeature OASIS = new OasisFeature();
    public static final LavaPoolsFeature LAVA_POOLS = new LavaPoolsFeature();
    public static final StoneFlatsFeature STONE_FLATS = new StoneFlatsFeature();
    public static final CalciteCliffsFeature CALCITE_CLIFFS = new CalciteCliffsFeature();
    public static final BadlandsBandsFeature BADLANDS_BANDS = new BadlandsBandsFeature();
    public static final CreekFeature CREEK = new CreekFeature();
    public static final SavannaGrassFeature SAVANNA_GRASS = new SavannaGrassFeature();
    public static final DesertCaveFeature DESERT_CAVE = new DesertCaveFeature(ModBiomes.DESERT_CAVES, Blocks.SANDSTONE, Blocks.SAND);
    public static final DesertCaveFeature RED_DESERT_CAVE = new DesertCaveFeature(ModBiomes.RED_DESERT_CAVES, Blocks.RED_SANDSTONE, Blocks.RED_SAND);
    public static final TrunkPlacerType<TemplateTrunkPlacer> TEMPLATE_TRUNK_PLACER = new TrunkPlacerType<>(TemplateTrunkPlacer.CODEC);
    public static final FoliagePlacerType<TemplateFoliagePlacer> TEMPLATE_FOLIAGE_PLACER = new FoliagePlacerType<>(TemplateFoliagePlacer.CODEC);

    private static final List<RegistryKey<Biome>> SWAMPS = List.of(BiomeKeys.SWAMP, BiomeKeys.MANGROVE_SWAMP);
    private static final List<RegistryKey<Biome>> JUNGLES = List.of(BiomeKeys.JUNGLE, BiomeKeys.SPARSE_JUNGLE, BiomeKeys.BAMBOO_JUNGLE, ModBiomes.MONTANE_JUNGLE, ModBiomes.LUSH_JUNGLE);
    private static final List<RegistryKey<Biome>> LUSH_BUSH_BIOMES = Stream.concat(SWAMPS.stream(), JUNGLES.stream()).filter(biome -> biome != ModBiomes.LUSH_JUNGLE).toList(); // it has its own, more of them
    private static final List<RegistryKey<Biome>> PLAINS = List.of(BiomeKeys.PLAINS, BiomeKeys.SUNFLOWER_PLAINS);
    private static final List<RegistryKey<Biome>> BIRCH_FORESTS = List.of(BiomeKeys.BIRCH_FOREST, BiomeKeys.OLD_GROWTH_BIRCH_FOREST);
    private static final List<RegistryKey<Biome>> OAK_FORESTS = List.of(BiomeKeys.FOREST, ModBiomes.DENSE_FOREST, BiomeKeys.DARK_FOREST);
    private static final List<RegistryKey<Biome>> MANGROVES = List.of(BiomeKeys.MANGROVE_SWAMP);
    private static final List<RegistryKey<Biome>> SPRUCE_AND_SNOWY = List.of(BiomeKeys.TAIGA, BiomeKeys.OLD_GROWTH_PINE_TAIGA, BiomeKeys.OLD_GROWTH_SPRUCE_TAIGA,
            BiomeKeys.SNOWY_TAIGA, ModBiomes.ALPINE_TAIGA, ModBiomes.DENSE_TAIGA, BiomeKeys.WINDSWEPT_FOREST, BiomeKeys.GROVE, BiomeKeys.SNOWY_PLAINS, BiomeKeys.ICE_SPIKES, BiomeKeys.SNOWY_SLOPES);
    private static final List<RegistryKey<Biome>> DESERTS = List.of(BiomeKeys.DESERT);
    private static final List<RegistryKey<Biome>> RIVERS = List.of(BiomeKeys.RIVER, BiomeKeys.FROZEN_RIVER);
    private static final List<RegistryKey<Biome>> SNOWY = List.of(BiomeKeys.SNOWY_PLAINS, BiomeKeys.SNOWY_TAIGA, BiomeKeys.GROVE); // the ones with grass to grow on
    private static final List<RegistryKey<Biome>> TAIGAS = List.of(BiomeKeys.TAIGA, BiomeKeys.OLD_GROWTH_PINE_TAIGA, BiomeKeys.OLD_GROWTH_SPRUCE_TAIGA, BiomeKeys.SNOWY_TAIGA, ModBiomes.ALPINE_TAIGA, ModBiomes.DENSE_TAIGA);
    private static final List<RegistryKey<Biome>> SAVANNAS = List.of(BiomeKeys.SAVANNA, BiomeKeys.SAVANNA_PLATEAU, BiomeKeys.WINDSWEPT_SAVANNA, ModBiomes.SAVANNA_GRASSLAND);

    public static void register() {
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "plant_clump"), PLANT_CLUMP);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "grass_patch"), GRASS_PATCH); // used by the vanilla grass overrides
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "setting_toggle"), SETTING_TOGGLE); // our grass/trees or vanilla, per world setting
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "lush_bush"), LUSH_BUSH);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "lush_jungle_bush"), LUSH_JUNGLE_BUSH); // in the lush jungle's JSON
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "river_bed"), RIVER_BED);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "frozen_river_ice"), FROZEN_RIVER_ICE);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "lily_pad_colony"), LILY_PAD_COLONY); // vanilla's swamp lily pads override
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "snow_drift"), SNOW_DRIFT);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "spanish_moss_clump"), SPANISH_MOSS_CLUMP);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "moss_vines_patch"), MOSS_VINES_PATCH);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "cave_patch"), CAVE_PATCH); // mycena groups
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "ore_clump"), ORE_CLUMP); // cerami
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "wheat_field"), WHEAT_FIELD);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "ice_peaks"), ICE_PEAKS);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "mountain_rock"), MOUNTAIN_ROCK); // in the montane jungle / alpine taiga JSONs
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "oasis"), OASIS); // in the oasis JSON
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "lava_pools"), LAVA_POOLS); // in the lava pools JSON
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "stony_flats"), STONE_FLATS); // these five in their biomes' JSONs
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "badlands_bands"), BADLANDS_BANDS);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "calcite_cliffs"), CALCITE_CLIFFS); // in the calcite cliffs JSON
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "creek"), CREEK);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "desert_cave"), DESERT_CAVE);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "red_desert_cave"), RED_DESERT_CAVE);
        Registry.register(Registries.FEATURE, Identifier.of("structuresexpanded", "savanna_grass"), SAVANNA_GRASS); // in the savanna grassland JSON
        // trees from structure/tree/<kind> as vanilla minecraft:tree features (tree variants)
        Registry.register(Registries.TRUNK_PLACER_TYPE, Identifier.of("structuresexpanded", "template_trunk_placer"), TEMPLATE_TRUNK_PLACER);
        Registry.register(Registries.FOLIAGE_PLACER_TYPE, Identifier.of("structuresexpanded", "template_foliage_placer"), TEMPLATE_FOLIAGE_PLACER);
        add("yellow_grass_clump", SWAMPS);
        add("cattail_clump", SWAMPS);
        add("ficinia_clump", SWAMPS);
        add("sparganium_clump", SWAMPS);
        add("pink_grass_clump", PLAINS);
        add("lomandra_clump", BIRCH_FORESTS);
        add("dicksonia_clump", OAK_FORESTS);
        add("lycoris_clump", List.of(BiomeKeys.PLAINS, BiomeKeys.SUNFLOWER_PLAINS, BiomeKeys.FOREST, ModBiomes.DENSE_FOREST)); // bunches of 2-6
        add("yellow_bulb_grass_clump", BIRCH_FORESTS);
        add("waratah", MANGROVES); // grows on the mud
        add("small_dripleaf_clump", MANGROVES); // in shallow water by the land
        add("big_dripleaf_water_clump", MANGROVES);
        add("big_dripleaf_clump", MANGROVES); // on the mud at the water's edge
        add("blue_weeds_clump", SNOWY);
        add("orange_weeds_clump", BIRCH_FORESTS);
        add("lush_bush", LUSH_BUSH_BIOMES); // only where lush caves lie below (they need humid ground, which plains never are)
        add("river_bed", RIVERS, GenerationStep.Feature.UNDERGROUND_ORES);
        BiomeModifications.addFeature(BiomeSelectors.tag(ConventionalBiomeTags.IS_SNOWY), GenerationStep.Feature.UNDERGROUND_ORES, // iceolite in every snowy biome, y 0-30, veins of about 3-7
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of("structuresexpanded", "iceolite_ore"))); // with vanilla's sand/clay disks, before seagrass
        add("ice_peaks", List.of(BiomeKeys.ICE_SPIKES, BiomeKeys.SNOWY_PLAINS, BiomeKeys.SNOWY_TAIGA), GenerationStep.Feature.LOCAL_MODIFICATIONS); // round the ice spire, where icebergs go in the sea
        add("frozen_river_ice", List.of(BiomeKeys.FROZEN_RIVER), GenerationStep.Feature.TOP_LAYER_MODIFICATION); // after vanilla freezes the water
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.TOP_LAYER_MODIFICATION,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of("structuresexpanded", "snow_drift"))); // after vanilla's snow
        // creeks: in every chunk, not only the creek biome's, so their valleys (up to 40 blocks out) never stop at a chunk edge
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld().or(BiomeSelectors.includeByKey(ModBiomes.DENSE_FOREST, ModBiomes.DENSE_TAIGA,
                ModBiomes.OASIS, ModBiomes.WEBBED_CAVES, ModBiomes.DESERT_CAVES, ModBiomes.RED_DESERT_CAVES, ModBiomes.SAVANNA_GRASSLAND, ModBiomes.COLD_PLAINS, ModBiomes.CALCITE_CLIFFS)), GenerationStep.Feature.RAW_GENERATION,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of("structuresexpanded", "creek")));
        add("cerami_ore", DESERTS, GenerationStep.Feature.UNDERGROUND_ORES); // clumps of 3-6 in the sandstone under the sand
        for (String iridium : List.of("iridium_ore", "deepslate_iridium_ore")) { // clumps of 1-3, y -30..30, in the warm biomes lush caves form under
            add(iridium, Stream.concat(JUNGLES.stream(), MANGROVES.stream()).toList(), GenerationStep.Feature.UNDERGROUND_ORES);
        }
        add("iridium_ore_montane", List.of(ModBiomes.MONTANE_JUNGLE), GenerationStep.Feature.UNDERGROUND_ORES); // the same clumps on up through the mountain, y 30..260
        add("emerald_ore_montane", List.of(ModBiomes.MONTANE_JUNGLE), GenerationStep.Feature.UNDERGROUND_ORES); // vanilla emerald veins, 50 a chunk, y 150..270
        for (String ore : List.of("stony_flats_coal", "stony_flats_iron", "stony_flats_copper")) { // the flats' ores are mostly these: extra veins over vanilla's, y -16..80
            add(ore, List.of(ModBiomes.STONE_FLATS, ModBiomes.LAVA_POOLS), GenerationStep.Feature.UNDERGROUND_ORES);
        }
        add("thick_grass_patch", PLAINS); // big patches with thick grass in the middle, only in some areas (foliage noise); off with Natural Grass
        add("dry_grass_patch", DESERTS); // big, far apart; the Natural Grass setting turns them off
        add("lily_pad_clump", List.of(BiomeKeys.RIVER)); // along the banks, some with water hyacinths / white / red water lilies (not frozen rivers: ice forms after plants)
        add("bougainvillea_patch", MANGROVES); // lush cave tops get theirs from LushBushFeature
        add("bougainvillea_lush_caves", List.of(BiomeKeys.LUSH_CAVES));
        add("sword_grass_clump", List.of(BiomeKeys.RIVER));
        add("moss_vines_lush_caves", List.of(BiomeKeys.LUSH_CAVES)); // moss vines grow only in lush caves
        for (String mushroom : List.of("cave_brown_mushroom", "cave_red_mushroom", "anthracophyllum_cave", "spanish_moss_caves", "blue_mycena_caves", "brown_mycena_caves", "orange_mycena_caves", "pink_mycena_caves")) { // every overworld biome reaches below y=0, the two with their own floors stay as they are
            BiomeModifications.addFeature(BiomeSelectors.foundInOverworld().and(BiomeSelectors.excludeByKey(BiomeKeys.DEEP_DARK, BiomeKeys.LUSH_CAVES)), GenerationStep.Feature.VEGETAL_DECORATION,
                    RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of("structuresexpanded", mushroom)));
        }
        add("blue_mycena_caves", List.of(BiomeKeys.DEEP_DARK)); // the deep dark's only mycena
        add("dark_forest_brown_mushroom", List.of(BiomeKeys.DARK_FOREST)); // vanilla's own patches land on the canopy there (MOTION_BLOCKING): these use the ground under it
        add("dark_forest_red_mushroom", List.of(BiomeKeys.DARK_FOREST));
        List<RegistryKey<Biome>> leptospermum = Stream.concat(SPRUCE_AND_SNOWY.stream(), Stream.of(ModBiomes.COLD_PLAINS)).toList();
        add("green_leptospermum_patch", leptospermum); // clumps like the grass patches, green commonest
        add("white_leptospermum_patch", leptospermum);
        add("pink_leptospermum_patch", leptospermum);
        // Wild crop patches: 4-16 crops of one kind at random growth stages, each kind in 1 of 80 chunks of its biomes.
        add("carrot_patch", PLAINS);
        add("potato_patch", Stream.concat(PLAINS.stream(), BIRCH_FORESTS.stream()).toList());
        add("beetroot_patch", TAIGAS);
        add("sweet_berry_patch", TAIGAS);
        add("wheat_patch", SAVANNAS);
        add("wheat_field", PLAINS); // big fields of ripe wheat round the spots the Farmer's Home set picks
        add("ball_bush_clump", List.of(BiomeKeys.SAVANNA)); // groups of 2-7, savanna only
    }

    private static void add(String name, List<RegistryKey<Biome>> biomes) {
        add(name, biomes, GenerationStep.Feature.VEGETAL_DECORATION);
    }

    private static void add(String name, List<RegistryKey<Biome>> biomes, GenerationStep.Feature step) {
        BiomeModifications.addFeature(BiomeSelectors.includeByKey(biomes), step,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of("structuresexpanded", name)));
    }

    // Plants, snow and the like left on ground a feature took away (worldgen sends no block updates); bottom up, so a tall plant's top goes too.
    public static void dropLoose(WorldAccess world, BlockPos.Mutable pos, int from, int to) {
        for (int y = from; y <= to; y++) {
            BlockState state = world.getBlockState(pos.setY(y));
            if (!state.isAir() && !state.canPlaceAt(world, pos)) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
            }
        }
    }
}
