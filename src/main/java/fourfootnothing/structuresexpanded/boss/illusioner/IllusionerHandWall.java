package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

// Phase 5: the guard hand cupping the Illusioner is solid: a ring of barrier blocks (with a roof) inside the hand's hitbox, so players
// can't walk through the hand to it, but still hit the hand from outside. Gone when the hand breaks or moves on.
final class IllusionerHandWall {

    private static final double INNER = 2.4, OUTER = 3.6;
    private static final int HEIGHT = 6;
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    // Only into air, never into a player.
    static List<BlockPos> place(ServerWorld world, Vec3d stand) {
        List<BlockPos> placed = new ArrayList<>();
        BlockPos base = BlockPos.ofFloored(stand);
        int r = (int) Math.ceil(OUTER);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double distance = Math.hypot(base.getX() + dx + 0.5 - stand.x, base.getZ() + dz + 0.5 - stand.z);
                for (int dy = 0; dy <= HEIGHT; dy++) {
                    boolean wall = distance >= INNER && distance <= OUTER && dy < HEIGHT, roof = distance <= OUTER && dy == HEIGHT;
                    BlockPos pos = base.add(dx, dy, dz);
                    if ((wall || roof) && PupilArena.isClear(world.getBlockState(pos)) && world.getEntitiesByClass(PlayerEntity.class, new Box(pos), player -> true).isEmpty()) {
                        world.setBlockState(pos, Blocks.BARRIER.getDefaultState(), FLAGS);
                        placed.add(pos);
                    }
                }
            }
        }
        return placed;
    }

    static void remove(ServerWorld world, List<BlockPos> placed) {
        for (BlockPos pos : placed) {
            if (world.getBlockState(pos).isOf(Blocks.BARRIER)) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
            }
        }
        placed.clear();
    }
}
