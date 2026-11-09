package fourfootnothing.structuresexpanded.boss.copperca;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossArenas;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Phase 3 moves up: after the slam a stone brick floor spreads across the temple's open top, level with the copper ring around the
// dome (one block below the top grass), then he and everyone in the temple are teleported onto it. Anyone getting under it again is
// lifted back up, and the floor under him turns to copper, weathers and returns to stone bricks. He dies up there and his loot lands
// there; 30s later the players, XP and any loot left go down to where the trials happen and the floor is gone. A reset takes it down
// too. The placed blocks are saved on him, so a restart can't leave it behind.
public class CoppercaRooftop {

    private static final int RING_LAYER = 47;         // the copper ring's layer in the temple's bottom piece
    private static final int INSET = 8;               // the open top starts this far in from the temple's sides
    private static final int RING_WIDTH = 6;          // the walls and top grass around it: players there go down too
    private static final int HEADROOM = 16;
    private static final double SPREAD_SPEED = 1.0;   // blocks per tick
    private static final double TOP_DISTANCE = 10.0, FLOOR_DISTANCE = 3.0; // players land this far from the middle
    private static final int STAIN_RADIUS = 1, STAGE_TICKS = 30, REMOVE_TICKS = 600;
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS; // no neighbour updates or drops
    private static final BlockState FLOOR = Blocks.STONE_BRICKS.getDefaultState();
    private static final List<BlockState> STAGES = List.of(Blocks.COPPER_BLOCK.getDefaultState(), Blocks.EXPOSED_COPPER.getDefaultState(),
            Blocks.WEATHERED_COPPER.getDefaultState(), Blocks.OXIDIZED_COPPER.getDefaultState());
    private static final AttachmentType<List<BlockPos>> PLACED = AttachmentRegistry.createPersistent(Structuresexpanded.id("copperca_rooftop"), BlockPos.CODEC.listOf());

    private static final class Rooftop {
        final ServerWorld world;
        final Vec3d floor, top;     // the middle of the trials' floor / of the rooftop, at standing height
        final List<BlockPos> cells; // nearest the middle first
        final Set<BlockPos> floorCells;
        final Map<BlockPos, Integer> stained = new HashMap<>(); // copper under him -> ticks since it turned
        final BlockBox area;
        int age, next;
        boolean raised;
        int removeIn = -1;          // -1 = he's alive

        Rooftop(ServerWorld world, Vec3d floor, Vec3d top, List<BlockPos> cells, BlockBox area) {
            this.world = world;
            this.floor = floor;
            this.top = top;
            this.cells = cells;
            this.floorCells = new HashSet<>(cells);
            this.area = area;
        }
    }

    private static final Map<UUID, Rooftop> rooftops = new HashMap<>(); // Copperca -> his rooftop

    public static void register() {
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            rooftops.values().forEach(rooftop -> takeDown(rooftop.world, rooftop.cells, rooftop.floor));
            rooftops.clear();
        });
    }

    // The slam: starts laying the floor. Summoned outside a temple the fight just stays on the ground.
    public static void start(ServerWorld world, LivingEntity copperca) {
        Vec3d floor = CoppercaLeash.getSpawn(world, copperca);
        BlockBox temple = BossArenas.structureBox(world, BlockPos.ofFloored(floor), CoppercaTempleRestore.COPPER_TEMPLE);
        if (temple == null) {
            return;
        }
        int y = temple.getMinY() + RING_LAYER;
        Vec3d top = new Vec3d((temple.getMinX() + temple.getMaxX() + 1) / 2.0, y + 1, (temple.getMinZ() + temple.getMaxZ() + 1) / 2.0);
        List<BlockPos> cells = new ArrayList<>();
        for (BlockPos pos : BlockPos.iterate(temple.getMinX() + INSET, y, temple.getMinZ() + INSET, temple.getMaxX() - INSET, y, temple.getMaxZ() - INSET)) {
            if (world.getBlockState(pos).isAir()) {
                cells.add(pos.toImmutable());
            }
        }
        BlockBox area = BlockBox.encompassPositions(cells).orElse(null);
        if (area == null) {
            return;
        }
        cells.sort(Comparator.comparingDouble(pos -> pos.getSquaredDistance(top)));
        copperca.setAttached(PLACED, cells);
        rooftops.put(copperca.getUuid(), new Rooftop(world, floor, top, cells, area));
        CoppercaDisplays.playSound(world, top, "minecraft:block.beacon.power_select", 3.0F, 0.6F);
    }

    // Every tick for a living Copperca.
    public static void tick(ServerWorld world, LivingEntity copperca) {
        Rooftop rooftop = rooftops.get(copperca.getUuid());
        if (rooftop == null) {
            if (copperca.hasAttached(PLACED)) { // a restart cut the fight short
                reset(world, copperca);
            }
        } else if (rooftop.raised && !over(rooftop, copperca)) { // knocked off the rooftop (down, or onto the walls / grass around it): he flies back
            CoppercaLeash.recall(world, copperca);
        } else if (rooftop.raised) {
            stain(world, rooftop, copperca.getBlockPos().down());
        }
    }

    // Standing (or jumping) over one of the rooftop's blocks.
    private static boolean over(Rooftop rooftop, LivingEntity copperca) {
        int floor = (int) rooftop.top.y - 1;
        return copperca.getY() >= floor && rooftop.floorCells.contains(new BlockPos(copperca.getBlockX(), floor, copperca.getBlockZ()));
    }

    // The floor under his feet turns to copper (blocks already weathering carry on).
    private static void stain(ServerWorld world, Rooftop rooftop, BlockPos feet) {
        for (BlockPos pos : BlockPos.iterate(feet.add(-STAIN_RADIUS, 0, -STAIN_RADIUS), feet.add(STAIN_RADIUS, 0, STAIN_RADIUS))) {
            if (rooftop.floorCells.contains(pos) && !rooftop.stained.containsKey(pos)) {
                rooftop.stained.put(pos.toImmutable(), 0);
                world.setBlockState(pos, STAGES.getFirst(), FLAGS);
                CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 2, 0.3, 0.05, 0.3, 0.0);
            }
        }
    }

    // One stage every STAGE_TICKS, then back to stone bricks.
    private static void weather(ServerWorld world, Rooftop rooftop) {
        rooftop.stained.entrySet().removeIf(cell -> {
            int age = cell.getValue() + 1;
            cell.setValue(age);
            if (age % STAGE_TICKS != 0) {
                return false;
            }
            int stage = age / STAGE_TICKS;
            world.setBlockState(cell.getKey(), stage < STAGES.size() ? STAGES.get(stage) : FLOOR, FLAGS);
            return stage >= STAGES.size();
        });
    }

    // The middle of his rooftop, at standing height (null without one).
    @Nullable
    public static Vec3d top(UUID copperca) {
        Rooftop rooftop = rooftops.get(copperca);
        return rooftop == null ? null : rooftop.top;
    }

    // Fight over without a winner: floor gone, him back at his spawn.
    public static void reset(ServerWorld world, LivingEntity copperca) {
        rooftops.remove(copperca.getUuid());
        List<BlockPos> placed = copperca.removeAttached(PLACED);
        if (placed != null) {
            Vec3d floor = CoppercaLeash.getSpawn(world, copperca);
            takeDown(world, placed, floor);
            copperca.setPosition(floor);
            copperca.setVelocity(Vec3d.ZERO);
        }
    }

    // His death burst: the floor goes in 30s.
    public static void defeated(UUID copperca) {
        Rooftop rooftop = rooftops.get(copperca);
        if (rooftop != null) {
            rooftop.removeIn = REMOVE_TICKS;
        }
    }

    // Every tick per world.
    public static void worldTick(ServerWorld world) {
        Iterator<Map.Entry<UUID, Rooftop>> iterator = rooftops.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Rooftop> entry = iterator.next();
            Rooftop rooftop = entry.getValue();
            if (rooftop.world != world) {
                continue;
            }
            weather(world, rooftop);
            if (rooftop.removeIn >= 0) {
                if (rooftop.removeIn > 0) {
                    rooftop.removeIn--;
                } else if (world.shouldTickEntityAt(BlockPos.ofFloored(rooftop.top))) { // waits while unloaded: items there couldn't be moved down
                    takeDown(world, rooftop.cells, rooftop.floor);
                    iterator.remove();
                }
            } else if (rooftop.next < rooftop.cells.size()) {
                spread(world, rooftop);
            } else if (!rooftop.raised) {
                raise(world, rooftop, world.getEntity(entry.getKey()));
            } else {
                liftBack(world, rooftop);
            }
        }
    }

    private static void spread(ServerWorld world, Rooftop rooftop) {
        double reach = ++rooftop.age * SPREAD_SPEED;
        while (rooftop.next < rooftop.cells.size() && Math.sqrt(rooftop.cells.get(rooftop.next).getSquaredDistance(rooftop.top)) <= reach) {
            BlockPos pos = rooftop.cells.get(rooftop.next++);
            if (world.getBlockState(pos).isAir()) {
                world.setBlockState(pos, FLOOR, FLAGS);
                if (world.getRandom().nextInt(4) == 0) {
                    CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 1, 0.3, 0.05, 0.3, 0.0);
                }
            }
        }
        if (rooftop.age % 4 == 0) {
            CoppercaDisplays.playSound(world, rooftop.top, "minecraft:block.stone.place", 3.0F, 0.6F + rooftop.age * 0.02F);
        }
    }

    // The floor is down: he and the players go up. Waits while his chunk isn't loaded (if he died, defeated() ends it).
    private static void raise(ServerWorld world, Rooftop rooftop, Entity entity) {
        if (!(entity instanceof LivingEntity copperca) || !copperca.isAlive()) {
            return;
        }
        rooftop.raised = true;
        CoppercaLeash.cancel(world, copperca);
        CoppercaLeash.moveSpawn(copperca, rooftop.top);
        copperca.setPosition(rooftop.top);
        copperca.setVelocity(Vec3d.ZERO);
        BlockBox temple = CoppercaTempleRestore.getTempleArea(world, copperca).expand(2);
        for (ServerPlayerEntity player : world.getPlayers(player -> CoppercaDisplays.isFighter(player) && temple.contains(player.getBlockPos()))) {
            put(world, player, rooftop.top, TOP_DISTANCE);
        }
        CoppercaDisplays.playSound(world, rooftop.top, "minecraft:entity.enderman.teleport", 3.0F, 0.8F);
        CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, rooftop.top.x, rooftop.top.y + 1.0, rooftop.top.z, 40, 1.0, 1.0, 1.0, 0.1);
    }

    // Back for more after dying, or came in through the temple: there's no other way up while building is blocked.
    private static void liftBack(ServerWorld world, Rooftop rooftop) {
        BlockBox area = rooftop.area;
        for (ServerPlayerEntity player : world.getPlayers(player -> CoppercaDisplays.isFighter(player) && player.getY() < rooftop.top.y - 1
                && player.getBlockX() >= area.getMinX() && player.getBlockX() <= area.getMaxX() && player.getBlockZ() >= area.getMinZ() && player.getBlockZ() <= area.getMaxZ())) {
            put(world, player, rooftop.top, TOP_DISTANCE);
        }
    }

    // Everyone on top and everything lying there down to the floor, then the rooftop goes.
    private static void takeDown(ServerWorld world, List<BlockPos> placed, Vec3d floor) {
        BlockBox area = BlockBox.encompassPositions(placed).orElse(null);
        if (area == null) {
            return;
        }
        Box above = above(area);
        for (ServerPlayerEntity player : world.getPlayers(player -> CoppercaDisplays.isFighter(player) && above.contains(player.getPos()))) {
            put(world, player, floor, FLOOR_DISTANCE);
        }
        for (Entity entity : world.getEntitiesByClass(Entity.class, above, entity -> entity instanceof ItemEntity || entity instanceof ExperienceOrbEntity)) {
            entity.setPosition(floor.add(0, 0.5, 0));
            entity.setVelocity(Vec3d.ZERO);
        }
        for (BlockPos pos : placed) {
            BlockState state = world.getBlockState(pos);
            if (state == FLOOR || STAGES.contains(state)) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
            }
        }
    }

    // The rooftop, the walls and grass around it and the air over them.
    private static Box above(BlockBox area) {
        return Box.from(area).expand(RING_WIDTH, 0, RING_WIDTH).stretch(0, HEADROOM, 0);
    }

    // On the side of the spot they're on, keeping their view; no fall damage.
    private static void put(ServerWorld world, ServerPlayerEntity player, Vec3d spot, double distance) {
        Vec3d away = new Vec3d(player.getX() - spot.x, 0, player.getZ() - spot.z);
        Vec3d to = spot.add((away.lengthSquared() < 0.01 ? new Vec3d(1, 0, 0) : away.normalize()).multiply(distance));
        player.stopRiding();
        player.networkHandler.requestTeleport(new PlayerPosition(to, Vec3d.ZERO, 0, 0), PositionFlag.ROT);
        player.onLanding();
        CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, to.x, to.y + 1.0, to.z, 20, 0.4, 0.8, 0.4, 0.05);
    }
}
