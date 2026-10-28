package fourfootnothing.structuresexpanded.structure;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ServerWorldAccess;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Illagers living in the illager camp's tents (vanilla puts villagers in houses with extra mob pieces; here they're added to the
// tent's entities as it spawns them): 1-3 pillagers / vindicators on free floor spots under the roof, equipped like natural ones.
// Same world seed + spot always gives the same ones, so every chunk of a tent agrees.
public class StructureResidents {

    private static final Set<Identifier> ILLAGER_TENTS = Set.of(Structuresexpanded.id("tent/illager_camp_tent_beds"),
            Structuresexpanded.id("tent/illager_camp_tent_lab"), Structuresexpanded.id("tent/illager_camp_tent_library"));
    private static final String[] ILLAGERS = {"minecraft:pillager", "minecraft:vindicator"};
    private static final long SALT = 0x7E47L;

    public static List<StructureTemplate.StructureEntityInfo> add(List<StructureTemplate.StructureEntityInfo> entities, Identifier template,
            List<StructureTemplate.PalettedBlockInfoList> palettes, ServerWorldAccess world, BlockPos origin) {
        if (!ILLAGER_TENTS.contains(template) || palettes.isEmpty()) {
            return entities;
        }
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        palettes.getFirst().getAll().forEach(info -> blocks.put(info.pos(), info.state()));
        List<BlockPos> spots = new ArrayList<>(blocks.keySet().stream().filter(pos -> free(blocks, pos)).sorted().toList());
        Random random = Random.create(world.toServerWorld().getSeed() ^ origin.asLong() ^ template.hashCode() ^ SALT);
        Util.shuffle(spots, random);
        List<StructureTemplate.StructureEntityInfo> all = new ArrayList<>(entities);
        for (BlockPos spot : spots.subList(0, Math.min(spots.size(), 1 + random.nextInt(3)))) {
            NbtCompound nbt = new NbtCompound();
            nbt.putString("id", ILLAGERS[random.nextInt(ILLAGERS.length)]);
            all.add(new StructureTemplate.StructureEntityInfo(Vec3d.ofBottomCenter(spot), spot, nbt));
        }
        return all;
    }

    // Air with air above, a full block below and a roof somewhere overhead.
    private static boolean free(Map<BlockPos, BlockState> blocks, BlockPos pos) {
        BlockState below = blocks.get(pos.down());
        if (!isAir(blocks, pos) || !isAir(blocks, pos.up()) || below == null || !below.isOpaqueFullCube()) {
            return false;
        }
        for (BlockPos up = pos.up(2); blocks.containsKey(up); up = up.up()) {
            if (!blocks.get(up).isAir()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAir(Map<BlockPos, BlockState> blocks, BlockPos pos) {
        BlockState state = blocks.get(pos);
        return state != null && state.isAir();
    }
}
