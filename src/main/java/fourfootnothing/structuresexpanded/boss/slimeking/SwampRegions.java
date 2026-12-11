package fourfootnothing.structuresexpanded.boss.slimeking;

import fourfootnothing.structuresexpanded.world.ModBiomes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// One swamp biome as a whole: the swamp ground joined to a spot, followed on a 16-block grid over the biome source (swamp, mangrove swamp).
// Named by its grid point furthest west (then north), so every spot in it gets the same name. Each grid point's swamp is worked out once and kept.
final class SwampRegions {

    private static final int GRID = 16, SURFACE_Y = 64, MAX_POINTS = 8192; // shortcut: a swamp over ~1400 blocks across splits, never seen that big
    private static final Set<RegistryKey<Biome>> SWAMPS = Set.of(BiomeKeys.SWAMP, BiomeKeys.MANGROVE_SWAMP);
    private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final Map<Long, Long> REGION = new ConcurrentHashMap<>(); // grid point -> its swamp's name

    private SwampRegions() {
    }

    static boolean isSwamp(RegistryEntry<Biome> biome) {
        return SWAMPS.stream().anyMatch(biome::matchesKey);
    }

    static void clear() {
        REGION.clear();
    }

    // The swamp this spot is in (empty if no grid point round it is swamp).
    static OptionalLong of(ServerWorld world, BlockPos pos) {
        int gx = Math.floorDiv(pos.getX(), GRID), gz = Math.floorDiv(pos.getZ(), GRID);
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                long point = key(gx + dx, gz + dz);
                Long known = REGION.get(point);
                if (known != null) {
                    return OptionalLong.of(known);
                }
                if (swamp(world, gx + dx, gz + dz)) {
                    return OptionalLong.of(fill(world, gx + dx, gz + dz));
                }
            }
        }
        return OptionalLong.empty();
    }

    // Every swamp grid point joined to this one: named by the smallest, each kept.
    private static long fill(ServerWorld world, int startX, int startZ) {
        Set<Long> seen = new HashSet<>(), swamp = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] {startX, startZ});
        seen.add(key(startX, startZ));
        swamp.add(key(startX, startZ));
        int minX = startX, minZ = startZ;
        while (!queue.isEmpty() && swamp.size() < MAX_POINTS) {
            int[] at = queue.poll();
            if (at[0] < minX || at[0] == minX && at[1] < minZ) {
                minX = at[0];
                minZ = at[1];
            }
            for (int[] step : STEPS) {
                int x = at[0] + step[0], z = at[1] + step[1];
                if (seen.add(key(x, z)) && swamp(world, x, z)) {
                    swamp.add(key(x, z));
                    queue.add(new int[] {x, z});
                }
            }
        }
        long name = key(minX, minZ);
        swamp.forEach(point -> REGION.put(point, name));
        return name;
    }

    private static boolean swamp(ServerWorld world, int gx, int gz) {
        MultiNoiseUtil.MultiNoiseSampler noise = world.getChunkManager().getNoiseConfig().getMultiNoiseSampler();
        ModBiomes.NO_CREEKS.set(true); // creeks don't change "is it swamp"; tracing them across a whole swamp stalled its first kill
        try {
            return isSwamp(world.getChunkManager().getChunkGenerator().getBiomeSource().getBiome(BiomeCoords.fromBlock(gx * GRID), BiomeCoords.fromBlock(SURFACE_Y),
                    BiomeCoords.fromBlock(gz * GRID), noise));
        } finally {
            ModBiomes.NO_CREEKS.set(false);
        }
    }

    private static long key(int gx, int gz) {
        return (long) gx << 32 | gz & 0xFFFFFFFFL;
    }
}
