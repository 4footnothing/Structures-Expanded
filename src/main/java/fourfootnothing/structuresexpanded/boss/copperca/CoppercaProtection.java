package fourfootnothing.structuresexpanded.boss.copperca;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Keeps a Copper Temple safe from explosions and endermen while its Copperca is alive (used by ExplosionImplMixin / EndermanPickUpBlockGoalMixin).
public class CoppercaProtection {

    private static final int MARGIN = 2; // extra blocks protected around the temple

    private static final Map<RegistryKey<World>, List<BlockBox>> areas = new HashMap<>(); // world -> temples with a living Copperca
    private static final Map<RegistryKey<World>, List<BlockBox>> fighting = new HashMap<>(); // world -> temples whose Copperca is in a fight

    // Every tick per world, with that world's Coppercas.
    public static void update(ServerWorld world, List<? extends LivingEntity> coppercas) {
        List<BlockBox> boxes = new ArrayList<>(), fights = new ArrayList<>();
        for (LivingEntity copperca : coppercas) {
            if (copperca.isAlive()) {
                BlockBox box = CoppercaTempleRestore.getTempleArea(world, copperca).expand(MARGIN);
                boxes.add(box);
                // in a fight: he locked onto a player and someone is still close (his fight resets once nobody is)
                if (CoppercaMusic.isEngaged(copperca.getUuid()) && StructureBosses.nearestFighter(world, copperca.getPos(), StructureBosses.FIGHT_RANGE) != null) {
                    fights.add(box);
                }
            }
        }
        put(areas, world, boxes);
        put(fighting, world, fights);
    }

    private static void put(Map<RegistryKey<World>, List<BlockBox>> map, ServerWorld world, List<BlockBox> boxes) {
        if (boxes.isEmpty()) {
            map.remove(world.getRegistryKey());
        } else {
            map.put(world.getRegistryKey(), boxes);
        }
    }

    // Inside a temple whose Copperca is fighting right now (no building to get in then).
    public static boolean isFightingAt(World world, BlockPos pos) {
        return fighting.getOrDefault(world.getRegistryKey(), List.of()).stream().anyMatch(box -> box.contains(pos));
    }

    public static boolean isProtected(World world, BlockPos pos) {
        return isNearProtected(world, pos, 0);
    }

    // Also counts blocks up to 'extra' blocks outside the protected area.
    public static boolean isNearProtected(World world, BlockPos pos, int extra) {
        List<BlockBox> boxes = areas.get(world.getRegistryKey());
        if (boxes != null) {
            for (BlockBox box : boxes) {
                if (box.expand(extra).contains(pos)) {
                    return true;
                }
            }
        }
        return false;
    }
}
