package fourfootnothing.structuresexpanded.graveyard;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// A cleared grave's chest: its two halves get the tier's two loot tables (chests/outpost/graveyard_<tier>_a / _b), and until someone looks
// inside it shows a spinning gold ingot and a glowing outline seen through blocks (like the chests on Lancaster's ship). Breaking the chest
// takes its marker away at once (the outline is a plank box inside the chest: left for the next update it showed as a squashed plank).
class GraveyardChests {

    static final String TAG = "graveyard_marker";
    private static final int GLOW = 0xFFD24A;
    private static final float INGOT_SIZE = 0.45F;
    private static final float INSET = 1 / 16F + 0.005F; // a chest's sides are a pixel in from its block's
    private static final int SPIN_TICKS = 10; // per quarter turn, = Graveyards.CHECK

    static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, entity) -> {
            if (state.isOf(Blocks.CHEST) && world instanceof ServerWorld server) {
                server.getEntitiesByClass(DisplayEntity.class, new Box(pos).expand(2), display -> display.getCommandTags().contains(TAG)).forEach(DisplayEntity::discard);
            }
        });
    }

    // False if the chest is gone (broken before its dead was killed).
    static boolean fill(Graveyards.Yard yard, int grave, int tier) {
        boolean filled = false;
        List<BlockPos> halves = yard.chest(grave);
        for (int i = 0; i < halves.size(); i++) {
            if (yard.world.getBlockEntity(halves.get(i)) instanceof LootableContainerBlockEntity chest) {
                chest.setLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE, Structuresexpanded.id("chests/outpost/graveyard_" + tier + (i == 0 ? "_a" : "_b"))));
                chest.setLootTableSeed(yard.world.getRandom().nextLong());
                chest.markDirty();
                filled = true;
            }
        }
        return filled;
    }

    // Every 10 ticks: markers on cleared graves' chests nobody has opened yet, gone once opened or broken.
    static void update(Graveyards.Yard yard, int cleared) {
        ServerWorld world = yard.world;
        double yaw = world.getTime() / SPIN_TICKS * Math.PI / 2;
        for (int wave = 0; wave < cleared; wave++) {
            int grave = yard.order[wave];
            List<BlockPos> halves = yard.chest(grave);
            boolean unopened = halves.stream().anyMatch(half -> world.getBlockEntity(half) instanceof LootableContainerBlockEntity chest && chest.getLootTable() != null);
            List<UUID> shown = yard.markers.get(grave);
            if (unopened && shown == null) {
                yard.markers.put(grave, summon(world, halves));
            } else if (shown != null && (!unopened || shown.stream().anyMatch(id -> world.getEntity(id) == null))) { // opened, or a half broken: summoned again for what is left
                shown.forEach(id -> CoppercaDisplays.discard(world, id));
                yard.markers.remove(grave);
            } else if (shown != null) {
                CoppercaDisplays.animateItem(world, shown.getFirst(), INGOT_SIZE, yaw, SPIN_TICKS);
            }
        }
    }

    static void clear(Graveyards.Yard yard) {
        yard.markers.values().forEach(ids -> ids.forEach(id -> CoppercaDisplays.discard(yard.world, id)));
        yard.markers.clear();
    }

    private static List<UUID> summon(ServerWorld world, List<BlockPos> halves) {
        List<UUID> ids = new ArrayList<>();
        Vec3d top = halves.stream().map(Vec3d::ofCenter).reduce(Vec3d.ZERO, Vec3d::add).multiply(1.0 / halves.size()).add(0, 0.95, 0);
        ids.add(CoppercaDisplays.summonItem(world, top, new ItemStack(Items.GOLD_INGOT), TAG, CoppercaDisplays.transform(new float[] {INGOT_SIZE, INGOT_SIZE, INGOT_SIZE}, new float[] {0, 0, 0}, 0), 1));
        // a chest block display is always drawn as a single chest, so two halves gave two outlines: one plain box filling the
        // chest's shape (hidden inside it) gives the double chest's outline instead
        List<BlockPos> chests = halves.stream().filter(half -> world.getBlockEntity(half) instanceof LootableContainerBlockEntity).toList();
        if (!chests.isEmpty()) {
            BlockBox box = BlockBox.encompassPositions(chests).orElseThrow();
            ids.add(CoppercaDisplays.summonBlock(world, new Vec3d(box.getMinX(), box.getMinY(), box.getMinZ()), Blocks.OAK_PLANKS.getDefaultState(), TAG,
                    new float[] {box.getBlockCountX() - 2 * INSET, 14 / 16F - INSET, box.getBlockCountZ() - 2 * INSET}, new float[] {INSET, 0.005F, INSET}));
        }
        for (UUID id : ids) {
            if (world.getEntity(id) instanceof DisplayEntity display) {
                display.setBrightness(new Brightness(15, 15));
                display.setGlowing(true);
                display.setGlowColorOverride(GLOW);
            }
        }
        return ids;
    }
}
