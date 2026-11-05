package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.StructureWorldAccess;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// Every grown tree, worldgen or sapling, dips sparse leaves under its canopy. Each matches the leaf above it, so azalea trees mix both kinds.
// They come in clumps, mostly from the canopy rim: seeds (rim leaves 3x as likely as ones in the middle), then each seed's neighbours half the time.
public final class SparseLeaves {

    public static final int CLEARANCE = 2; // air kept under a sparse block, so it stays the lowest block of its column
    private static final float CHANCE = 0.24F;
    private static final Map<Block, Float> CHANCES = Map.of(Blocks.MANGROVE_LEAVES, 0.36F, Blocks.PALE_OAK_LEAVES, 0.18F);
    private static final float NEAR_GROUND = 0.1F; // leaves one block above the ground: the sparse block would reach it
    private static final float SEED_RIM = 0.75F, SEED_INNER = 0.25F, SPREAD = 0.5F; // of the chance; overall about the same amount as one even roll

    private SparseLeaves() {
    }

    public static void decorate(StructureWorldAccess world, Set<BlockPos> leaves, Random random) {
        GameRules rules = world.toServerWorld().getGameRules();
        if (!rules.getBoolean(StructureSettings.CUSTOM_PLANTS) || !rules.getBoolean(StructureSettings.SPARSE_LEAVES)) {
            return;
        }
        Map<BlockPos, Float> spots = new HashMap<>(); // leaf -> its full chance
        for (BlockPos leaf : leaves) {
            Block block = world.getBlockState(leaf).getBlock();
            float chance = ModBlocks.SPARSE_LEAVES.containsKey(block) ? CHANCES.getOrDefault(block, CHANCE) * room(world, leaf) : 0;
            if (chance > 0) {
                spots.put(leaf.toImmutable(), chance);
            }
        }
        Set<BlockPos> seeds = new HashSet<>();
        spots.forEach((leaf, chance) -> {
            if (random.nextFloat() < chance * (rim(world, leaf) ? SEED_RIM : SEED_INNER)) {
                seeds.add(leaf);
            }
        });
        Set<BlockPos> chosen = new HashSet<>(seeds);
        spots.forEach((leaf, chance) -> {
            if (!seeds.contains(leaf) && Direction.Type.HORIZONTAL.stream().anyMatch(side -> seeds.contains(leaf.offset(side))) && random.nextFloat() < SPREAD * chance / CHANCE) {
                chosen.add(leaf);
            }
        });
        for (BlockPos leaf : chosen) {
            world.setBlockState(leaf.down(), ModBlocks.SPARSE_LEAVES.get(world.getBlockState(leaf).getBlock()).getDefaultState(), Block.NOTIFY_LISTENERS);
        }
    }

    // On the canopy's edge: open air beside it on some side.
    private static boolean rim(StructureWorldAccess world, BlockPos leaf) {
        return Direction.Type.HORIZONTAL.stream().anyMatch(side -> !world.getBlockState(leaf.offset(side)).isIn(BlockTags.LEAVES));
    }

    // How much of the chance the space under a leaf allows: none over other leaves or under a filled gap, so sparse stays the lowest in its column.
    private static float room(StructureWorldAccess world, BlockPos leaf) {
        if (!world.isAir(leaf.down())) {
            return 0;
        }
        for (int down = 2; down <= CLEARANCE + 1; down++) {
            if (world.getBlockState(leaf.down(down)).isIn(BlockTags.LEAVES)) {
                return 0;
            }
        }
        BlockPos below = leaf.down(2);
        return world.isAir(below) ? 1 : world.getBlockState(below).isSolidBlock(world, below) ? NEAR_GROUND : 0;
    }
}
