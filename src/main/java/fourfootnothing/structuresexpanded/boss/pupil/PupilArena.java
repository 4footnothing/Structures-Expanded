package fourfootnothing.structuresexpanded.boss.pupil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.block.ArenaIceBlock;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.inventory.Inventory;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// The Illusioner's Pupil's arena: an ice circle (radius 23) around the snow tower at the floor of its room (the tower's own floor layer
// turns to ice with it and comes back when the circle goes), and the tower's roof above that floor, taken down layer by layer at the
// start and built back at the end. Summoned outside a tower: just the circle.
// The Illusioner's ice spire uses it too (its own Kind: radius 40, its own floor pattern, the spire's ice in the floor layer kept).
public final class PupilArena {

    static final int RADIUS = 23;
    static final int CLEAR_HEIGHT = 10;    // ice above the circle (frozen water pillars) is cleared up to here
    static final int REACH = 10;           // players this close to the middle are lifted into the fight (PupilTriggerRing shows it)
    private static final int ABOVE = 24;   // circle space above the circle
    private static final int GUARD_MARGIN = 2;             // blocks around the tower that can't be broken either
    private static final int NO_TOWER_TRIGGER = 12;
    private static final double SPOT_STEP = 1.5, SPOT_ROOM = 0.8; // free spots: tried this far apart, with this much room each way
    private static final int SPOT_TURNS = 12;
    public static final RegistryKey<Structure> TOWER = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("tower/snow_tower"));
    private static final BlockState CIRCLE = Blocks.PACKED_ICE.getDefaultState(), RIM = Blocks.BLUE_ICE.getDefaultState();

    private static final Map<Identifier, Kind> KINDS = new HashMap<>(); // by structure, for saved arenas
    private static final Map<UUID, PupilArena> BY_OWNER = new HashMap<>(); // running fights' arenas (saved attacks find theirs)

    // What an arena is like. saveFloor: the structure's own floor layer inside the circle is saved with the roof and the circle is laid
    // over all of it, not just into air (it comes back with the roof). floor: the circle's block at each spot.
    public record Kind(RegistryKey<Structure> structure, int radius, int reach, int reachBelow, boolean saveFloor, Floor floor) {
        public Kind {
            KINDS.put(structure.getValue(), this);
        }
    }

    // What makes an arena again after a load: its kind (by structure), home, the saved roof, roof blocks taken down / built back so far.
    public record State(Identifier kind, BlockPos home, List<Saved> roof, int removed, int built) {
        public static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("kind").forGetter(State::kind),
                BlockPos.CODEC.fieldOf("home").forGetter(State::home),
                Saved.CODEC.listOf().fieldOf("roof").forGetter(State::roof),
                Codec.INT.fieldOf("removed").forGetter(State::removed),
                Codec.INT.fieldOf("built").forGetter(State::built)
        ).apply(instance, State::new));
    }

    public interface Floor {
        BlockState at(int dx, int dz, int ring, int radius);
    }

    public static final Kind PUPIL = new Kind(TOWER, RADIUS, REACH, 64, true, (dx, dz, ring, radius) -> ring == radius ? RIM : CIRCLE);
    private static final int REMOVE_FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE_AND_SKIP_CALLBACKS_AND_DROPS; // no drops, no popping buttons
    private static final int BUILD_FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    // A roof block taken down (saved on the Pupil until it's back, PupilBoss.HOME).
    public record Saved(BlockPos pos, BlockState state) {
        public static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Saved::pos),
                BlockState.CODEC.fieldOf("state").forGetter(Saved::state)
        ).apply(instance, Saved::new));
    }

    public final ServerWorld world;
    public final Kind kind;
    public final int radius;
    public final Vec3d centre;   // the Pupil's spot
    public final int floorY;     // the circle's block layer = the room's floor
    @Nullable
    final BlockBox tower; // the tower's pieces, null if summoned elsewhere
    final List<Saved> roof; // bottom layer first
    private int removed, built; // roof blocks taken down (intro) / built back (end) so far

    private PupilArena(ServerWorld world, Kind kind, BlockPos home, @Nullable BlockBox tower, List<Saved> roof) {
        this.world = world;
        this.kind = kind;
        this.radius = kind.radius();
        this.centre = Vec3d.ofBottomCenter(home);
        this.floorY = home.getY() - 1;
        this.tower = tower;
        this.roof = roof;
    }

    // The arena around the Pupil's home; roof = what an earlier fight took down (or empty).
    static PupilArena of(ServerWorld world, BlockPos home, List<Saved> roof) {
        return of(world, PUPIL, home, roof);
    }

    public static PupilArena of(ServerWorld world, Kind kind, BlockPos home, List<Saved> roof) {
        StructureStart start = world.getStructureAccessor().getStructureContaining(home, entry -> entry.matchesKey(kind.structure()));
        // the pieces' own box: getBoundingBox() is padded for terrain adaptation
        BlockBox tower = start.hasChildren() ? BlockBox.encompass(start.getChildren().stream().map(StructurePiece::getBoundingBox).toList()).orElse(null) : null;
        return new PupilArena(world, kind, home, tower, new ArrayList<>(roof));
    }

    public State state() {
        return new State(kind.structure().getValue(), BlockPos.ofFloored(centre), List.copyOf(roof), removed, built);
    }

    public static PupilArena of(ServerWorld world, State state) {
        PupilArena arena = of(world, KINDS.get(state.kind()), state.home(), state.roof());
        arena.removed = state.removed();
        arena.built = state.built();
        return arena;
    }

    // Roof blocks the intro has taken down so far (kept in a saved fight).
    public int removed() {
        return removed;
    }

    public void removed(int count) {
        removed = count;
    }

    // A running fight's arena, by its boss (null: none).
    public static void register(UUID owner, @Nullable PupilArena arena) {
        if (arena == null) {
            BY_OWNER.remove(owner);
        } else {
            BY_OWNER.put(owner, arena);
        }
    }

    @Nullable
    public static PupilArena ofOwner(UUID owner) {
        return BY_OWNER.get(owner);
    }

    public static void clearOwners() {
        BY_OWNER.clear();
    }

    @Nullable
    public BlockBox tower() {
        return tower;
    }

    public List<Saved> roof() {
        return roof;
    }

    // Notes down every roof block above the room's floor (before taking it down), and with saveFloor the floor layer's own ice.
    public void saveRoof() {
        if (tower == null || !roof.isEmpty()) {
            return;
        }
        if (kind.saveFloor()) {
            forDisc(pos -> {
                BlockState state = world.getBlockState(pos);
                if (!state.isAir() && !(world.getBlockEntity(pos) instanceof Inventory)) {
                    roof.add(new Saved(pos.toImmutable(), state));
                }
            });
        }
        for (BlockPos pos : BlockPos.iterate(tower.getMinX(), floorY + 1, tower.getMinZ(), tower.getMaxX(), tower.getMaxY(), tower.getMaxZ())) {
            BlockState state = world.getBlockState(pos);
            if (!state.isAir() && !(world.getBlockEntity(pos) instanceof Inventory)) { // shortcut: containers (none in either roof) would lose their items; banners come back plain
                roof.add(new Saved(pos.toImmutable(), state));
            }
        }
        roof.sort(Comparator.comparingInt(saved -> saved.pos().getY())); // bottom layer first
    }

    public Box box() {
        return new Box(centre, centre).expand(radius + 10, 48, radius + 10);
    }

    public Vec3d surface(double x, double z) {
        return new Vec3d(x, floorY + 1, z);
    }

    public double horizontalDistance(Vec3d pos) {
        return Math.hypot(pos.x - centre.x, pos.z - centre.z);
    }

    // Inside the tower below its top (or near the Pupil when there's no tower): this player starts the fight / is lifted up.
    boolean inTower(ServerPlayerEntity player) {
        if (tower == null) {
            return player.squaredDistanceTo(centre) <= NO_TOWER_TRIGGER * NO_TOWER_TRIGGER;
        }
        BlockPos pos = player.getBlockPos();
        return pos.getX() >= tower.getMinX() && pos.getX() <= tower.getMaxX() && pos.getZ() >= tower.getMinZ() && pos.getZ() <= tower.getMaxZ()
                && pos.getY() >= tower.getMinY() && pos.getY() <= floorY;
    }

    // Close enough to the tower to be lifted into the fight.
    public boolean inReach(ServerPlayerEntity player) {
        double y = player.getY();
        return horizontalDistance(player.getPos()) <= kind.reach() && y >= floorY - kind.reachBelow() && y <= floorY + ABOVE;
    }

    // On the circle (or in the air above it); anywhere else, a player in the fight has left it.
    public boolean onCircle(Vec3d pos) {
        return horizontalDistance(pos) <= radius + 1.5 && pos.y >= floorY - 1.5 && pos.y <= floorY + ABOVE;
    }

    // The tower and the circle's space: players can't break, build on or blow up these blocks while the Pupil lives.
    public boolean guards(BlockPos pos) {
        if (tower != null && tower.expand(GUARD_MARGIN).contains(pos)) {
            return true;
        }
        return pos.getY() >= floorY - 1 && pos.getY() <= floorY + ABOVE && horizontalDistance(Vec3d.ofCenter(pos)) <= radius + 1;
    }

    // A free spot on the circle next to the Pupil, towards the given point, or the nearest free one around it (ice spikes stand on the circle).
    public Vec3d towerSpot(Vec3d towards, double distance) {
        Vec3d away = new Vec3d(towards.x - centre.x, 0, towards.z - centre.z);
        double facing = away.lengthSquared() < 0.01 ? 0 : Math.atan2(away.z, away.x);
        for (double out = distance; out <= radius - 2; out += SPOT_STEP) {
            for (int turn = 0; turn < SPOT_TURNS; turn++) {
                double angle = facing + (turn % 2 == 0 ? 1 : -1) * ((turn + 1) / 2) * 2 * Math.PI / SPOT_TURNS;
                Vec3d spot = surface(centre.x + Math.cos(angle) * out, centre.z + Math.sin(angle) * out);
                if (isOpen(spot)) {
                    return spot;
                }
            }
        }
        return surface(centre.x + Math.cos(facing) * distance, centre.z + Math.sin(facing) * distance);
    }

    // Room for a player here, with the circle under them.
    private boolean isOpen(Vec3d spot) {
        return world.isSpaceEmpty(new Box(spot.x - SPOT_ROOM, spot.y, spot.z - SPOT_ROOM, spot.x + SPOT_ROOM, spot.y + 2.2, spot.z + SPOT_ROOM))
                && !world.getBlockState(BlockPos.ofFloored(spot).down()).isAir();
    }

    // Ring r of the circle (blocks with r - 1 < distance <= r, ring 1 with the middle block), only where there's air, in the kind's floor pattern.
    public void placeRing(int ring) {
        int cx = (int) Math.floor(centre.x), cz = (int) Math.floor(centre.z);
        forRing(ring, pos -> {
            if (world.getBlockState(pos).isAir() || (kind.saveFloor() && tower != null && !(world.getBlockEntity(pos) instanceof Inventory))) { // no tower = nothing saved: only into air
                world.setBlockState(pos, ArenaIceBlock.of(kind.floor().at(pos.getX() - cx, pos.getZ() - cz, ring, radius)), BUILD_FLAGS); // no neighbour updates
                if (world.getBlockState(pos.up()).isOf(Blocks.SNOW)) {
                    world.setBlockState(pos.up(), Blocks.AIR.getDefaultState(), REMOVE_FLAGS); // snow lying there (none settles on the arena: snow_layer_cannot_survive_on)
                }
                if (world.getRandom().nextInt(4) == 0) {
                    CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 1, 0.3, 0.1, 0.3, 0.02);
                }
            }
        });
    }

    // Removes ring r of the circle and any ice above it (frozen pillars). Only ice goes, so the tower and trees stay. With saveFloor the
    // structure's own floor is put straight back under it, so nobody standing there (or the loot) drops a block.
    public void removeRing(int ring) {
        BlockStateParticleEffect bits = new BlockStateParticleEffect(ParticleTypes.BLOCK, CIRCLE);
        Map<BlockPos, BlockState> floorBlocks = new HashMap<>();
        roof.stream().filter(saved -> saved.pos().getY() == floorY).forEach(saved -> floorBlocks.put(saved.pos(), saved.state()));
        forRing(ring, floor -> {
            for (int dy = 0; dy <= CLEAR_HEIGHT; dy++) {
                BlockPos pos = floor.up(dy);
                BlockState state = world.getBlockState(pos);
                if (isIce(state) || state.isOf(Blocks.WATER)) { // water: ice that melted
                    BlockState under = dy == 0 ? floorBlocks.get(pos) : null;
                    world.setBlockState(pos, under != null ? under : Blocks.AIR.getDefaultState(), under != null ? BUILD_FLAGS : REMOVE_FLAGS);
                    if (world.getBlockState(pos.up()).isOf(Blocks.SNOW)) {
                        world.setBlockState(pos.up(), Blocks.AIR.getDefaultState(), REMOVE_FLAGS); // snow that settled on it
                    }
                    if (dy == 0 && world.getRandom().nextInt(3) == 0) {
                        CoppercaDisplays.particle(world, bits, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.1);
                    }
                }
            }
        });
    }

    // Room for a fight's ice (spikes, pillar, walls, platforms): air, or a snow layer it replaces.
    public static boolean isClear(BlockState state) {
        return state.isAir() || state.isOf(Blocks.SNOW);
    }

    // Vanilla ice, or the arenas' own ice and snow (ArenaIceBlock).
    public static boolean isIce(BlockState state) {
        return state.isOf(Blocks.PACKED_ICE) || state.isOf(Blocks.BLUE_ICE) || state.isOf(Blocks.ICE) || state.getBlock() instanceof ArenaIceBlock;
    }

    private void forDisc(java.util.function.Consumer<BlockPos> action) {
        for (int ring = 1; ring <= radius; ring++) {
            forRing(ring, action);
        }
    }

    private void forRing(int ring, java.util.function.Consumer<BlockPos> action) {
        int cx = (int) Math.floor(centre.x), cz = (int) Math.floor(centre.z);
        for (int dx = -ring; dx <= ring; dx++) {
            for (int dz = -ring; dz <= ring; dz++) {
                double distance = Math.hypot(dx, dz);
                if (distance <= ring && (distance > ring - 1 || ring == 1)) { // ring 1 takes the middle block too
                    action.accept(new BlockPos(cx + dx, floorY, cz + dz));
                }
            }
        }
    }

    // The roof over the floor in 'parts' shares, bottom up: takes share 'part' down at once (the floor layer's saved ice stays); returns
    // what was taken down.
    public List<Saved> removeRoof(int part, int parts) {
        List<Saved> above = roof.stream().filter(saved -> saved.pos().getY() > floorY).toList();
        List<Saved> taken = above.subList(above.size() * part / parts, above.size() * (part + 1) / parts);
        taken.forEach(saved -> world.setBlockState(saved.pos(), Blocks.AIR.getDefaultState(), REMOVE_FLAGS));
        removed = roof.size();
        return taken;
    }

    // Takes down the next roof layer (bottom up). False once the roof is gone.
    boolean removeRoofLayer() {
        while (removed < roof.size() && roof.get(removed).pos().getY() <= floorY) {
            removed++; // the saved floor layer isn't roof: the circle covers it
        }
        if (removed >= roof.size()) {
            return false;
        }
        int y = roof.get(removed).pos().getY();
        while (removed < roof.size() && roof.get(removed).pos().getY() == y) {
            Saved saved = roof.get(removed++);
            BlockPos pos = saved.pos();
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), REMOVE_FLAGS);
            if (world.getRandom().nextInt(2) == 0) {
                CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, saved.state()), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.1);
            }
        }
        CoppercaDisplays.playSound(world, new Vec3d(centre.x, y, centre.z), "minecraft:block.wool.break", 1.5F, 0.6F);
        return true;
    }

    // Builds the next roof layer back (bottom up). False once the roof is whole.
    public boolean buildRoofLayer() {
        if (built >= roof.size()) {
            return false;
        }
        int y = roof.get(built).pos().getY();
        while (built < roof.size() && roof.get(built).pos().getY() == y) {
            place(roof.get(built++));
        }
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, centre.x, y + 0.5, centre.z, 20, 3, 0.3, 3, 0.02);
        CoppercaDisplays.playSound(world, new Vec3d(centre.x, y, centre.z), "minecraft:block.wool.place", 1.5F, 0.8F);
        return true;
    }

    // Everything back at once: circle and pillars gone, roof whole (reset, server stop).
    public void restoreNow() {
        for (int ring = radius; ring >= 1; ring--) {
            removeRing(ring);
        }
        roof.forEach(this::place);
        built = roof.size();
    }

    // Only into air, our ice or snow that fell during the fight: never over something a player built there meanwhile.
    private void place(Saved saved) {
        BlockState now = world.getBlockState(saved.pos());
        if (now.isAir() || isIce(now) || now.isOf(Blocks.SNOW)) {
            world.setBlockState(saved.pos(), saved.state(), BUILD_FLAGS);
        }
    }
}
