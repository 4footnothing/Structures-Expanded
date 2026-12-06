package fourfootnothing.structuresexpanded.boss.slimeking;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.HashMap;
import java.util.Iterator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// The Slime King walks on water and lava: still water / lava at the surface under him turns to slime blocks (as wide as he is), and he's lifted onto
// them. They turn back 3 s after he's gone off them (all of them when the server stops), or at once when a player breaks one (no drop).
final class SlimeKingWater {

    private static final int KEEP_TICKS = 60, SURFACE_SEARCH = 3;
    private static final Map<ServerWorld, Map<BlockPos, Long>> SLIME = new HashMap<>(); // block -> game time it turns back
    private static final Set<BlockPos> WAS_LAVA = new HashSet<>(); // of those, the ones that were lava (shortcut: one set for every world, the Nether has no swamps)

    private SlimeKingWater() {
    }

    // Broken by a player: water again, nothing dropped.
    static void register() {
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (!(world instanceof ServerWorld server) || !SLIME.getOrDefault(server, Map.of()).containsKey(pos)) {
                return true;
            }
            SLIME.get(server).remove(pos);
            melt(server, pos);
            return false;
        });
    }

    static void tick(SlimeEntity boss, ServerWorld world) {
        boss.extinguish(); // lava can't hurt him (boss immunities); no flames on him either
        Map<BlockPos, Long> slime = SLIME.computeIfAbsent(world, w -> new HashMap<>());
        int reach = Math.max(0, MathHelper.ceil(boss.getWidth() / 2) - 1);
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dx = -reach; dx <= reach; dx++) { // the ones he stands on stay
            for (int dz = -reach; dz <= reach; dz++) {
                if (slime.containsKey(pos.set(boss.getBlockX() + dx, boss.getBlockY() - 1, boss.getBlockZ() + dz))) {
                    slime.put(pos.toImmutable(), world.getTime() + KEEP_TICKS);
                }
            }
        }
        int surface = surface(world, boss);
        if (surface == Integer.MIN_VALUE) {
            return;
        }
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                pos.set(boss.getBlockX() + dx, surface, boss.getBlockZ() + dz);
                if (fluid(world, pos) && world.getFluidState(pos).isStill()) {
                    if (world.getBlockState(pos).isOf(Blocks.LAVA)) {
                        WAS_LAVA.add(pos.toImmutable());
                    }
                    world.setBlockState(pos, Blocks.SLIME_BLOCK.getDefaultState());
                    slime.put(pos.toImmutable(), world.getTime() + KEEP_TICKS);
                }
            }
        }
        if (boss.getY() < surface + 1) {
            boss.setPosition(boss.getX(), surface + 1, boss.getZ()); // up out of the water onto them
        }
    }

    // The water's top block under him (his feet in it, or just over it), or MIN_VALUE.
    private static int surface(ServerWorld world, SlimeEntity boss) {
        BlockPos.Mutable pos = new BlockPos.Mutable(boss.getBlockX(), boss.getBlockY() + SURFACE_SEARCH, boss.getBlockZ());
        for (int i = 0; i < SURFACE_SEARCH * 2; i++, pos.move(0, -1, 0)) {
            if (fluid(world, pos) && !fluid(world, pos.up())) {
                return pos.getY() >= boss.getBlockY() - 1 ? pos.getY() : Integer.MIN_VALUE;
            }
        }
        return Integer.MIN_VALUE;
    }

    private static boolean fluid(ServerWorld world, BlockPos pos) {
        return world.getBlockState(pos).isOf(Blocks.WATER) || world.getBlockState(pos).isOf(Blocks.LAVA);
    }

    static void tickWorld(ServerWorld world) {
        Map<BlockPos, Long> slime = SLIME.get(world);
        if (slime == null) {
            return;
        }
        Iterator<Map.Entry<BlockPos, Long>> it = slime.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Long> entry = it.next();
            if (world.getTime() >= entry.getValue() && world.isChunkLoaded(entry.getKey())) { // an unloaded one turns back once it's loaded again
                melt(world, entry.getKey());
                it.remove();
            }
        }
    }

    static void clear() {
        SLIME.forEach((world, slime) -> slime.keySet().forEach(pos -> melt(world, pos)));
        SLIME.clear();
        WAS_LAVA.clear();
    }

    private static void melt(ServerWorld world, BlockPos pos) {
        boolean lava = WAS_LAVA.remove(pos);
        if (world.getBlockState(pos).isOf(Blocks.SLIME_BLOCK)) {
            world.setBlockState(pos, (lava ? Blocks.LAVA : Blocks.WATER).getDefaultState());
        }
    }
}
