package fourfootnothing.structuresexpanded.structure;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.naturesfollowers.NaturesFollowers;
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
import java.util.function.Function;

// Mobs living in our structures, added to a template's entities as it spawns them (vanilla puts villagers in houses with extra
// mob pieces), on free floor spots under the roof: 1-3 pillagers / vindicators in the illager camp's tents (equipped like natural
// ones), 4-6 Nature's Followers in the glow berry house. Same world seed + spot always gives the same ones, so every chunk agrees.
public class StructureResidents {

    private record Residents(int min, int max, Function<Random, NbtCompound> mob) {
    }

    private static final String[] ILLAGERS = {"minecraft:pillager", "minecraft:vindicator"};
    private static final Residents TENT = new Residents(1, 3, random -> {
        NbtCompound nbt = new NbtCompound();
        nbt.putString("id", ILLAGERS[random.nextInt(ILLAGERS.length)]);
        return nbt;
    });
    private static final Map<Identifier, Residents> RESIDENTS = Map.of(
            Structuresexpanded.id("tent/illager_camp_tent_beds"), TENT,
            Structuresexpanded.id("tent/illager_camp_tent_lab"), TENT,
            Structuresexpanded.id("tent/illager_camp_tent_library"), TENT,
            Structuresexpanded.id("natures_followers/natures_followers_glow_berry"), new Residents(4, 6, random -> NaturesFollowers.resident()));
    private static final long SALT = 0x7E47L;

    public static List<StructureTemplate.StructureEntityInfo> add(List<StructureTemplate.StructureEntityInfo> entities, Identifier template,
            List<StructureTemplate.PalettedBlockInfoList> palettes, ServerWorldAccess world, BlockPos origin) {
        Residents residents = RESIDENTS.get(template);
        if (residents == null || palettes.isEmpty()) {
            return entities;
        }
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        palettes.getFirst().getAll().forEach(info -> blocks.put(info.pos(), info.state()));
        List<BlockPos> spots = new ArrayList<>(blocks.keySet().stream().filter(pos -> free(blocks, pos)).sorted().toList());
        Random random = Random.create(world.toServerWorld().getSeed() ^ origin.asLong() ^ template.hashCode() ^ SALT);
        Util.shuffle(spots, random);
        List<StructureTemplate.StructureEntityInfo> all = new ArrayList<>(entities);
        int count = residents.min() + random.nextInt(residents.max() - residents.min() + 1);
        for (BlockPos spot : spots.subList(0, Math.min(spots.size(), count))) {
            all.add(new StructureTemplate.StructureEntityInfo(Vec3d.ofBottomCenter(spot), spot, residents.mob().apply(random)));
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
