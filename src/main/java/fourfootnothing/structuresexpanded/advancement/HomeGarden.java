package fourfootnothing.structuresexpanded.advancement;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CocoaBlock;
import net.minecraft.block.CropBlock;
import net.minecraft.block.NetherWartBlock;
import net.minecraft.block.PitcherCropBlock;
import net.minecraft.block.SweetBerryBushBlock;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import org.jetbrains.annotations.Nullable;

// Home Garden: harvesting a grown crop of each kind (breaking it, or picking sweet berries). Melons, pumpkins and torchflowers count when
// broken (a grown torchflower crop turns into the flower).
public final class HomeGarden {

    private static final String PATH = "collection/home_garden";

    private HomeGarden() {
    }

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            String crop = crop(state);
            if (crop != null && player instanceof ServerPlayerEntity server) {
                ProgressAdvancements.grant(server, PATH, crop);
            }
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            BlockState state = world.getBlockState(hit.getBlockPos());
            if (player instanceof ServerPlayerEntity server && state.isOf(Blocks.SWEET_BERRY_BUSH) && state.get(SweetBerryBushBlock.AGE) > 1
                    && !player.getStackInHand(hand).isOf(Items.BONE_MEAL)) {
                ProgressAdvancements.grant(server, PATH, "sweet_berries");
            }
            return ActionResult.PASS;
        });
    }

    @Nullable
    private static String crop(BlockState state) {
        if (state.isOf(Blocks.WHEAT) || state.isOf(Blocks.CARROTS) || state.isOf(Blocks.POTATOES) || state.isOf(Blocks.BEETROOTS)) {
            return ((CropBlock) state.getBlock()).isMature(state) ? name(state) : null;
        }
        if (state.isOf(Blocks.MELON) || state.isOf(Blocks.PUMPKIN) || state.isOf(Blocks.TORCHFLOWER)) {
            return name(state);
        }
        if (state.isOf(Blocks.NETHER_WART)) {
            return state.get(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE ? "nether_wart" : null;
        }
        if (state.isOf(Blocks.COCOA)) {
            return state.get(CocoaBlock.AGE) == CocoaBlock.MAX_AGE ? "cocoa" : null;
        }
        if (state.isOf(Blocks.PITCHER_CROP)) {
            return state.get(PitcherCropBlock.AGE) == 4 ? "pitcher" : null;
        }
        if (state.isOf(Blocks.SWEET_BERRY_BUSH)) {
            return state.get(SweetBerryBushBlock.AGE) > 1 ? "sweet_berries" : null;
        }
        return null;
    }

    private static String name(BlockState state) {
        return Registries.BLOCK.getId(state.getBlock()).getPath(); // wheat, carrots, potatoes, beetroots, melon, pumpkin, torchflower
    }
}
