package fourfootnothing.structuresexpanded.boss.copperca;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

// Phase 3 slam: the floor around him turns to copper in an outward ripple, then each block returns to what it was.
public class CoppercaRipple {

    private static final int RADIUS = 8;
    private static final double SPEED = 0.6;   // blocks per tick the ripple spreads
    private static final int HOLD_TICKS = 12;  // how long each block stays copper
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS; // no neighbour updates or drops
    private static final BlockState COPPER = Blocks.COPPER_BLOCK.getDefaultState();

    private static class Cell {
        final BlockPos pos;
        final double dist;
        BlockState original;
        int placedAt = -1; // -1 = not reached yet
        boolean done = false;

        Cell(BlockPos pos, double dist) {
            this.pos = pos;
            this.dist = dist;
        }
    }

    private static class Ripple {
        final ServerWorld world;
        final Vec3d centre;
        final List<Cell> cells = new ArrayList<>(); // nearest first
        int age = 0;
        int next = 0;

        Ripple(ServerWorld world, Vec3d centre) {
            this.world = world;
            this.centre = centre;
        }
    }

    private static final List<Ripple> ripples = new ArrayList<>();

    // Finds the full floor blocks within RADIUS of where he landed.
    public static void start(ServerWorld world, Vec3d landing) {
        Ripple ripple = new Ripple(world, landing);
        BlockPos floor = BlockPos.ofFloored(landing.x, landing.y - 0.5, landing.z);
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                BlockPos top = dist <= RADIUS ? surface(world, floor.add(dx, 0, dz)) : null;
                if (top != null) {
                    ripple.cells.add(new Cell(top, dist));
                }
            }
        }
        ripple.cells.sort(Comparator.comparingDouble(cell -> cell.dist));
        ripples.add(ripple);
    }

    // Every tick per world.
    public static void tick(ServerWorld world) {
        Iterator<Ripple> iterator = ripples.iterator();
        while (iterator.hasNext()) {
            Ripple ripple = iterator.next();
            if (ripple.world != world) {
                continue;
            }
            ripple.age++;
            // Spread: blocks the front has reached turn to copper.
            double front = ripple.age * SPEED;
            boolean spread = false;
            while (ripple.next < ripple.cells.size() && ripple.cells.get(ripple.next).dist <= front) {
                Cell cell = ripple.cells.get(ripple.next++);
                BlockState state = world.getBlockState(cell.pos);
                if (state.isFullCube(world, cell.pos) && !state.hasBlockEntity()) {
                    cell.original = state;
                    cell.placedAt = ripple.age;
                    world.setBlockState(cell.pos, COPPER, FLAGS);
                    CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, cell.pos.getX() + 0.5, cell.pos.getY() + 1.05, cell.pos.getZ() + 0.5, 2, 0.3, 0.05, 0.3, 0.0);
                    spread = true;
                } else {
                    cell.done = true;
                }
            }
            if (spread && ripple.age % 2 == 0) {
                CoppercaDisplays.playSound(world, ripple.centre, "minecraft:block.copper.place", 1.0F, (float) (0.6 + front / RADIUS * 0.8));
            }
            // Fade: each block returns to its original after HOLD_TICKS.
            boolean finished = ripple.next >= ripple.cells.size();
            for (Cell cell : ripple.cells) {
                if (cell.placedAt >= 0 && !cell.done && ripple.age - cell.placedAt >= HOLD_TICKS) {
                    revert(world, cell);
                    CoppercaDisplays.particle(world, ParticleTypes.WAX_OFF, cell.pos.getX() + 0.5, cell.pos.getY() + 1.05, cell.pos.getZ() + 0.5, 1, 0.3, 0.05, 0.3, 0.0);
                }
                finished &= cell.done;
            }
            if (finished) {
                iterator.remove();
            }
        }
    }

    // Puts every block back straight away (server stopping).
    public static void revertAll() {
        for (Ripple ripple : ripples) {
            for (Cell cell : ripple.cells) {
                if (cell.placedAt >= 0 && !cell.done) {
                    revert(ripple.world, cell);
                }
            }
        }
        ripples.clear();
    }

    private static void revert(ServerWorld world, Cell cell) {
        cell.done = true;
        if (world.getBlockState(cell.pos) == COPPER) { // leave it if something else changed it meanwhile
            world.setBlockState(cell.pos, cell.original, FLAGS);
        }
    }

    // Top block of this column near floor level, if it's an exposed full block (no walls, slabs, chests or unbreakables).
    private static BlockPos surface(ServerWorld world, BlockPos column) {
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos pos = column.up(dy);
            BlockState state = world.getBlockState(pos);
            if (state.getCollisionShape(world, pos).isEmpty()) {
                continue; // air, grass, flowers...
            }
            boolean exposed = !world.getBlockState(pos.up()).isFullCube(world, pos.up());
            boolean usable = state.isFullCube(world, pos) && !state.hasBlockEntity() && state.getHardness(world, pos) >= 0;
            return exposed && usable ? pos.toImmutable() : null;
        }
        return null;
    }
}
