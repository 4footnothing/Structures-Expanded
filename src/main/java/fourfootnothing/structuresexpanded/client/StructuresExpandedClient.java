package fourfootnothing.structuresexpanded.client;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.client.music.CoppercaMusicClient;
import fourfootnothing.structuresexpanded.client.music.JukeboxTunes;
import fourfootnothing.structuresexpanded.client.render.CameraShake;
import fourfootnothing.structuresexpanded.client.render.MinerZombieRenderer;
import fourfootnothing.structuresexpanded.client.render.MineshaftSkeletonRenderer;
import fourfootnothing.structuresexpanded.client.render.MineshaftZombieRenderer;
import fourfootnothing.structuresexpanded.client.render.RedHuskRenderer;
import fourfootnothing.structuresexpanded.underground.MinerZombies;
import fourfootnothing.structuresexpanded.underground.MiningMobs;
import fourfootnothing.structuresexpanded.underground.RedHusks;
import fourfootnothing.structuresexpanded.underground.TntMiners;
import fourfootnothing.structuresexpanded.client.render.TntMinerZombieRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.entity.SlimeEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import fourfootnothing.structuresexpanded.client.render.SlimeCrownFeature;
import fourfootnothing.structuresexpanded.backport.Backports;
import fourfootnothing.structuresexpanded.client.render.CamelHuskRenderer;
import fourfootnothing.structuresexpanded.client.render.ParchedRenderer;
import fourfootnothing.structuresexpanded.client.render.CoppercaOrbClient;
import fourfootnothing.structuresexpanded.client.screen.ExplorationBookInfo;
import fourfootnothing.structuresexpanded.client.screen.ExplorationBookScreen;
import fourfootnothing.structuresexpanded.item.CreativeTab;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import fourfootnothing.structuresexpanded.item.SmithingUpgrade;
import net.minecraft.text.Text;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.block.Blocks;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.color.world.BiomeColors;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.world.biome.GrassColors;


// Client startup (fabric.mod.json -> "client").
public class StructuresExpandedClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        CoppercaMusicClient.init();
        JukeboxTunes.init();
        CoppercaOrbClient.init();
        CameraShake.init();
        EntityRendererRegistry.register(MinerZombies.TYPE, MinerZombieRenderer::new);
        EntityRendererRegistry.register(TntMiners.TYPE, TntMinerZombieRenderer::new);
        EntityRendererRegistry.register(MiningMobs.ZOMBIE, MineshaftZombieRenderer::new);
        EntityRendererRegistry.register(MiningMobs.SKELETON, MineshaftSkeletonRenderer::new);
        EntityRendererRegistry.register(RedHusks.TYPE, RedHuskRenderer::new);
        EntityRendererRegistry.register(Backports.PARCHED, ParchedRenderer::new);
        EntityRendererRegistry.register(Backports.CAMEL_HUSK, CamelHuskRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(ParchedRenderer.LAYER, ParchedRenderer::texturedModelData);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof SlimeEntityRenderer slime) {
                helper.register((FeatureRenderer) new SlimeCrownFeature(slime)); // raw: the helper's T can't be captured here, the renderer is a slime's
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(TakeoffClient::tick);
        ExplorationBookScreen.register();
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> { // upgrade stars after the name
            Text stars = SmithingUpgrade.stars(stack);
            if (stars != null && !lines.isEmpty()) {
                lines.set(0, lines.getFirst().copy().append(" ").append(stars));
            }
        });
        ItemGroupEvents.modifyEntriesEvent(CreativeTab.KEY).register(entries -> entries.addAll(ExplorationBookInfo.creativeTabStacks(entries.getContext().lookup())));

        // All plants are see-through; tinted stems take the biome's grass colour (tint index 0), Lomandra, Dicksonia, Waratah and Orange Weeds keep their own colours.
        BlockRenderLayerMap.putBlocks(BlockRenderLayer.CUTOUT, ModBlocks.YELLOW_GRASS, ModBlocks.PINK_GRASS, ModBlocks.CATTAIL, ModBlocks.FICINIA, ModBlocks.SPARGANIUM, ModBlocks.LOMANDRA, ModBlocks.DICKSONIA, ModBlocks.YELLOW_BULB_GRASS, ModBlocks.WARATAH, ModBlocks.POTTED_WARATAH, ModBlocks.LYCORIS, ModBlocks.POTTED_LYCORIS, ModBlocks.SWORD_GRASS, ModBlocks.BLUE_WEEDS, ModBlocks.ORANGE_WEEDS,
                ModBlocks.GREEN_LEPTOSPERMUM, ModBlocks.WHITE_LEPTOSPERMUM, ModBlocks.PINK_LEPTOSPERMUM, ModBlocks.THICK_DRY_GRASS, ModBlocks.BALL_BUSH, ModBlocks.THICK_GRASS);
        ColorProviderRegistry.BLOCK.register((state, world, pos, tintIndex) -> {
            if (tintIndex != 0) {
                return -1;
            }
            if (world == null || pos == null) {
                return GrassColors.getDefaultColor();
            }
            boolean upper = state.contains(TallPlantBlock.HALF) && state.get(TallPlantBlock.HALF) == DoubleBlockHalf.UPPER;
            return BiomeColors.getGrassColor(world, upper ? pos.down() : pos);
        }, ModBlocks.YELLOW_GRASS, ModBlocks.PINK_GRASS, ModBlocks.CATTAIL, ModBlocks.FICINIA, ModBlocks.SPARGANIUM, ModBlocks.YELLOW_BULB_GRASS, ModBlocks.SWORD_GRASS, ModBlocks.BLUE_WEEDS,
                ModBlocks.GREEN_LEPTOSPERMUM, ModBlocks.WHITE_LEPTOSPERMUM, ModBlocks.PINK_LEPTOSPERMUM, ModBlocks.BALL_BUSH, ModBlocks.THICK_GRASS);
        // Lily pad flowers: pad and grey stems take whatever colour the game gives lily pads.
        BlockRenderLayerMap.putBlocks(BlockRenderLayer.CUTOUT, ModBlocks.EICHHORNIA, ModBlocks.WATER_LILY, ModBlocks.RED_WATER_LILY, ModBlocks.LILY_PAD_BUNCH, ModBlocks.BOUGAINVILLEA, ModBlocks.BOUGAINVILLEA_PLANT,
                ModBlocks.SPANISH_MOSS, ModBlocks.SPANISH_MOSS_PLANT, ModBlocks.BROWN_ANTHRACOPHYLLUM, ModBlocks.YELLOW_ANTHRACOPHYLLUM, ModBlocks.BLUE_MYCENA, ModBlocks.BROWN_MYCENA, ModBlocks.ORANGE_MYCENA, ModBlocks.PINK_MYCENA, ModBlocks.MOSS_VINES, ModBlocks.LILY_PAD_STEM, ModBlocks.MOSSCERNA_TRAPDOOR, ModBlocks.MOSSCERNA_DOOR);
        ColorProviderRegistry.BLOCK.register((state, world, pos, tintIndex) -> tintIndex != 0 ? -1
                : MinecraftClient.getInstance().getBlockColors().getColor(Blocks.LILY_PAD.getDefaultState(), world, pos, 0), ModBlocks.EICHHORNIA, ModBlocks.WATER_LILY, ModBlocks.RED_WATER_LILY, ModBlocks.LILY_PAD_BUNCH, ModBlocks.LILY_PAD_STEM);
        BlockRenderLayerMap.putBlock(ModBlocks.ARENA_ICE, BlockRenderLayer.TRANSLUCENT); // like vanilla ice
        // Sparse leaves look and tint like the leaves they hang from.
        ModBlocks.SPARSE_LEAVES.forEach((leaves, sparse) -> {
            BlockRenderLayerMap.putBlock(sparse, BlockRenderLayer.CUTOUT_MIPPED);
            ColorProviderRegistry.BLOCK.register((state, world, pos, tintIndex) -> tintIndex != 0 ? -1
                    : MinecraftClient.getInstance().getBlockColors().getColor(leaves.getDefaultState(), world, pos, 0), sparse);
        });
    }
}
