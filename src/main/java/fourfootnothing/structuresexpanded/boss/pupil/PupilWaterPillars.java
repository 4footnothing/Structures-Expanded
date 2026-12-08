package fourfootnothing.structuresexpanded.boss.pupil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.block.ArenaIceBlock;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.dynamic.Codecs;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.UUID;

// Phase 1 of the Illusioner's Pupil, every 20s: the circle bubbles under 4-8 spots (players first, the rest random), then water spouts
// shaped like upturned icicles shoot up (damage + launch) and freeze into real ice spikes (blue ice at the base, then packed ice,
// fading to ice towards the tip and edges, ragged borders). 20s later each spike is torn out: lifted into the air, turned upside
// down and slammed tip first into the circle (damage + launch around it), which absorbs it: it sinks in while a ripple of ice
// blocks pops up and spreads out from where it hit. Saved with the world (shape, frozen blocks, water and torn-out pieces made again).
public final class PupilWaterPillars {

    private static final int MIN_SPIKES = 4, MAX_SPIKES = 8;
    private static final double KEEP_OUT = 4.5; // spike centres stay this far from the Pupil, so a spike never encases it
    private static final double APART = 5;      // between random spikes
    private static final int WARN = 30, RISE = 8, HOLD = 12, STAND = 400;
    private static final int LIFT = 12, TURN = 12, DROP = 4, SINK = 12, STEP = 2; // topple ticks; displays updated every STEP ticks
    private static final double LIFT_HEIGHT = 6;
    private static final int RIPPLE = 7; // ripple radius: everyone on it is hit
    private static final int HEIGHT = 10;            // fits under PupilArena.CLEAR_HEIGHT
    private static final double BASE = 2.6, TOP = 0.3; // spike radius: BASE + TOP at the bottom, TOP at the tip
    private static final double BLEND = 0.12;        // how ragged the ice colour borders are
    private static final float DAMAGE = 6;
    private static final double LAUNCH = 1.3;
    private static final int MIN_RING = 8; // random spikes stay off the tower top
    private static final BlockState WATER = Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState();

    private static final BlockState[] ICES = {Blocks.BLUE_ICE.getDefaultState(), Blocks.PACKED_ICE.getDefaultState(), Blocks.ICE.getDefaultState()};

    private static final class Pillar {
        static final Codec<Pillar> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("pupil").forGetter(p -> p.pupil),
                BlockPos.CODEC.fieldOf("base").forGetter(p -> p.base),
                Codec.INT_STREAM.xmap(IntStream::toArray, IntStream::of).fieldOf("shape").forGetter(p -> packShape(p)), // dx, dy, dz, ice for each block
                BlockPos.CODEC.listOf().fieldOf("frozen").forGetter(p -> p.frozen),
                Piece.CODEC.listOf().fieldOf("pieces").forGetter(p -> p.pieces),
                Codecs.VECTOR_3F.optionalFieldOf("axis").forGetter(p -> Optional.ofNullable(p.axis)),
                Codec.INT.fieldOf("age").forGetter(p -> p.age)
        ).apply(instance, (pupil, base, packed, frozen, pieces, axis, age) -> {
            List<Voxel> shape = new ArrayList<>();
            for (int i = 0; i + 3 < packed.length; i += 4) {
                shape.add(new Voxel(base.add(packed[i], packed[i + 1], packed[i + 2]), ICES[Math.clamp(packed[i + 3], 0, ICES.length - 1)]));
            }
            Pillar p = new Pillar(pupil, base, shape);
            p.frozen.addAll(frozen);
            p.pieces.addAll(pieces);
            p.axis = axis.orElse(null);
            p.age = age;
            p.loaded = true;
            return p;
        }));

        final UUID pupil;
        final BlockPos base; // the circle block in the middle
        final List<Voxel> shape; // the spike, worked out up front so the bubbles and the water have its exact shape
        final List<BlockPos> frozen = new ArrayList<>();
        final List<UUID> water = new ArrayList<>();
        final List<Piece> pieces = new ArrayList<>(); // the torn-out spike
        Vector3f axis; // it turns over around this (horizontal)
        int age;
        boolean loaded; // read from a save: its water / torn-out pieces are made again

        Pillar(UUID pupil, BlockPos base, List<Voxel> shape) {
            this.pupil = pupil;
            this.base = base;
            this.shape = shape;
        }
    }

    private static int[] packShape(Pillar pillar) {
        int[] packed = new int[pillar.shape.size() * 4];
        for (int i = 0; i < pillar.shape.size(); i++) {
            Voxel voxel = pillar.shape.get(i);
            BlockPos offset = voxel.pos().subtract(pillar.base);
            packed[i * 4] = offset.getX();
            packed[i * 4 + 1] = offset.getY();
            packed[i * 4 + 2] = offset.getZ();
            packed[i * 4 + 3] = voxel.ice().isOf(Blocks.BLUE_ICE) ? 0 : voxel.ice().isOf(Blocks.PACKED_ICE) ? 1 : 2;
        }
        return packed;
    }

    // One block of the spike and the ice it freezes into.
    private record Voxel(BlockPos pos, BlockState ice) {
    }

    // One block of a torn-out spike: a display at the spike's pivot, offset to where the block was.
    private record Piece(UUID id, Vector3f offset, BlockState state) {
        static final Codec<Piece> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codecs.VECTOR_3F.fieldOf("offset").forGetter(Piece::offset),
                BlockState.CODEC.fieldOf("state").forGetter(Piece::state)
        ).apply(instance, (offset, state) -> new Piece(null, offset, state)));
    }

    private static final SavedList<Pillar> PILLARS = new SavedList<>("pupil_spikes", Pillar.CODEC);

    static void register() { // loads the saved list's type at startup
    }

    static void start(ServerWorld world, LivingEntity pupil, PupilArena arena) {
        start(world, pupil, arena, MIN_SPIKES + world.getRandom().nextInt(MAX_SPIKES - MIN_SPIKES + 1));
    }

    public static void start(ServerWorld world, LivingEntity pupil, PupilArena arena, int count) {
        start(world, pupil, arena, count, List.of(pupil.getPos()), KEEP_OUT);
    }

    // No spike centre closer than keepOut to any of these points (the Illusioner: the arena's middle and itself), so none can trap it.
    public static void start(ServerWorld world, LivingEntity pupil, PupilArena arena, int count, List<Vec3d> avoid, double keepOut) {
        List<Vec3d> spots = new ArrayList<>();
        for (ServerPlayerEntity player : StructureBosses.fighters(world, arena.centre, arena.radius + 2)) {
            if (spots.size() < count) {
                Vec3d spot = player.getPos();
                for (Vec3d point : avoid) {
                    spot = awayFrom(point, spot, keepOut);
                }
                spots.add(spot);
            }
        }
        for (int tries = 0; spots.size() < count && tries < count * 10; tries++) {
            double angle = world.getRandom().nextDouble() * Math.PI * 2, distance = MIN_RING + world.getRandom().nextDouble() * (arena.radius - 2 - MIN_RING);
            Vec3d spot = arena.centre.add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
            if (spots.stream().allMatch(other -> Math.hypot(other.x - spot.x, other.z - spot.z) >= APART)
                    && avoid.stream().allMatch(point -> Math.hypot(point.x - spot.x, point.z - spot.z) >= keepOut)) {
                spots.add(spot);
            }
        }
        for (Vec3d spot : spots) {
            BlockPos base = BlockPos.ofFloored(spot.x, arena.floorY, spot.z);
            PILLARS.of(world).add(new Pillar(pupil.getUuid(), base, shape(world, base)));
        }
        CoppercaDisplays.playSound(world, arena.centre, "minecraft:block.bubble_column.upwards_ambient", 3F, 0.6F);
    }

    // A player right next to the Pupil gets their spike pushed out beside it, along the line from the Pupil.
    private static Vec3d awayFrom(Vec3d pupil, Vec3d spot, double keepOut) {
        double dx = spot.x - pupil.x, dz = spot.z - pupil.z, distance = Math.hypot(dx, dz);
        if (distance >= keepOut) {
            return spot;
        }
        double angle = distance < 1e-3 ? 0 : Math.atan2(dz, dx);
        return new Vec3d(pupil.x + Math.cos(angle) * keepOut, spot.y, pupil.z + Math.sin(angle) * keepOut);
    }

    static void tick(ServerWorld world) {
        Iterator<Pillar> it = PILLARS.of(world).iterator();
        while (it.hasNext()) {
            Pillar pillar = it.next();
            if (SavedList.waits(world, pillar.pupil)) {
                continue;
            }
            if (pillar.loaded) {
                restore(world, pillar);
            }
            int age = ++pillar.age;
            Vec3d top = Vec3d.ofCenter(pillar.base).add(0, 0.6, 0);
            if (age < WARN) {
                if (age % 3 == 0) { // bubbles over the spike's exact footprint
                    for (Voxel voxel : pillar.shape) {
                        if (voxel.pos().getY() == pillar.base.getY() + 1 && world.getRandom().nextInt(2) == 0) {
                            CoppercaDisplays.particle(world, world.getRandom().nextBoolean() ? ParticleTypes.SPLASH : ParticleTypes.BUBBLE_POP,
                                    voxel.pos().getX() + 0.5, voxel.pos().getY() + 0.05, voxel.pos().getZ() + 0.5, 2, 0.3, 0.05, 0.3, 0.05);
                        }
                    }
                }
            } else if (age == WARN) {
                rise(world, pillar, top);
            } else if (age == WARN + RISE + HOLD) {
                freeze(world, pillar);
            } else if (age >= WARN + RISE + HOLD + STAND && !topple(world, pillar, age - WARN - RISE - HOLD - STAND)) {
                it.remove();
            }
        }
    }

    // Read from a save: the risen water, or the torn-out spike's pieces round its middle (posed again on its next step).
    private static void restore(ServerWorld world, Pillar pillar) {
        pillar.loaded = false;
        if (pillar.age >= WARN && pillar.age < WARN + RISE + HOLD) {
            waterColumns(pillar).forEach((bottom, height) -> pillar.water.add(CoppercaDisplays.summonBlock(world, Vec3d.of(bottom), WATER, PupilBoss.FX_TAG,
                    new float[] {1, height, 1}, new float[] {0, 0, 0})));
        }
        Vec3d pivot = Vec3d.ofBottomCenter(pillar.base.up()).add(0, HEIGHT / 2.0, 0);
        for (int i = 0; i < pillar.pieces.size(); i++) {
            Piece piece = pillar.pieces.get(i);
            pillar.pieces.set(i, new Piece(CoppercaDisplays.summonBlock(world, pivot, piece.state(), PupilBoss.FX_TAG,
                    new AffineTransformation(new Vector3f(piece.offset()), null, null, null), STEP), piece.offset(), piece.state()));
        }
    }

    // Bottom block -> height of each column of the spike to come.
    private static Map<BlockPos, Integer> waterColumns(Pillar pillar) {
        Map<BlockPos, Integer> columns = new HashMap<>();
        for (Voxel voxel : pillar.shape) {
            columns.merge(voxel.pos().withY(pillar.base.getY() + 1), 1, Integer::sum);
        }
        return columns;
    }

    // Spike radius at a height share t (0 = on the circle, 1 = the tip): wide base, quickly narrowing to a needle.
    private static double radius(double t) {
        return BASE * (1 - t) * (1 - t) + TOP;
    }

    // Every block of the spike (layers of shrinking discs), with its ice: blue ice gives way to packed ice and then ice going up
    // and outwards, with ragged edges between them.
    private static List<Voxel> shape(ServerWorld world, BlockPos base) {
        List<Voxel> shape = new ArrayList<>();
        int reach = (int) Math.ceil(radius(0));
        for (int layer = 0; layer < HEIGHT; layer++) {
            double t = (layer + 0.5) / HEIGHT, r = radius(t);
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    double distance = Math.hypot(dx, dz);
                    if (distance <= r) {
                        double paleness = t + 0.25 * distance / radius(0) + world.getRandom().nextGaussian() * BLEND;
                        shape.add(new Voxel(base.add(dx, layer + 1, dz),
                                paleness < 0.35 ? Blocks.BLUE_ICE.getDefaultState() : paleness < 0.7 ? Blocks.PACKED_ICE.getDefaultState() : Blocks.ICE.getDefaultState()));
                    }
                }
            }
        }
        return shape;
    }

    // The water shoots up out of the circle in the spike's exact shape (one glass column per column of ice to come; the spike
    // narrows going up, so each column is solid from the bottom); everyone on it is thrown up.
    private static void rise(ServerWorld world, Pillar pillar, Vec3d top) {
        Vec3d middle = new Vec3d(pillar.base.getX() + 0.5, pillar.base.getY() + 1, pillar.base.getZ() + 0.5);
        waterColumns(pillar).forEach((bottom, height) -> {
            float[] scale = {1, height, 1};
            UUID id = CoppercaDisplays.summonBlock(world, Vec3d.of(bottom), WATER, PupilBoss.FX_TAG, scale, new float[] {0, -HEIGHT - 1, 0}); // under the circle, hidden by it
            CoppercaDisplays.animate(world, id, scale, new float[] {0, 0, 0}, 0, RISE);
            pillar.water.add(id);
        });
        CoppercaDisplays.particle(world, ParticleTypes.SPLASH, top.x, top.y + HEIGHT / 2.0, top.z, 100, 1.2, HEIGHT / 2.0, 1.2, 0.2);
        CoppercaDisplays.particle(world, ParticleTypes.FALLING_WATER, top.x, top.y + HEIGHT, top.z, 40, 1.2, 0.5, 1.2, 0);
        CoppercaDisplays.playSound(world, top, "minecraft:entity.player.splash.high_speed", 2F, 0.6F);
        Entity pupil = world.getEntity(pillar.pupil);
        double reach = radius(0) + 0.3;
        Box column = new Box(middle.x - reach, middle.y - 1, middle.z - reach, middle.x + reach, middle.y + HEIGHT, middle.z + reach);
        for (ServerPlayerEntity player : world.getEntitiesByClass(ServerPlayerEntity.class, column, CoppercaDisplays::isFighter)) {
            player.damage(world, pupil instanceof LivingEntity living ? world.getDamageSources().mobAttack(living) : world.getDamageSources().magic(), DAMAGE);
            player.setVelocity(player.getVelocity().x, LAUNCH, player.getVelocity().z);
            player.velocityModified = true;
        }
    }

    // The water turns into the real ice spike (only into air, never inside a player).
    private static void freeze(ServerWorld world, Pillar pillar) {
        pillar.water.forEach(id -> CoppercaDisplays.discard(world, id));
        pillar.water.clear();
        for (Voxel voxel : pillar.shape) {
            BlockPos pos = voxel.pos();
            if (PupilArena.isClear(world.getBlockState(pos)) && world.getEntitiesByClass(ServerPlayerEntity.class, new Box(pos), player -> true).isEmpty()) {
                world.setBlockState(pos, ArenaIceBlock.of(voxel.ice())); // lets light through (ArenaIceBlock)
                pillar.frozen.add(pos);
            }
        }
        Vec3d middle = Vec3d.ofCenter(pillar.base).add(0, HEIGHT / 2.0, 0);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, middle.x, middle.y, middle.z, 60, 1.5, HEIGHT / 2.0, 1.5, 0.03);
        CoppercaDisplays.playSound(world, middle, "minecraft:entity.player.hurt_freeze", 2F, 0.6F);
        CoppercaDisplays.playSound(world, middle, "minecraft:block.glass.place", 2F, 0.5F);
    }

    // Tick t of the spike being torn out (lifted, turned over, slammed down, sunk into the circle); false once it's gone.
    private static boolean topple(ServerWorld world, Pillar pillar, int t) {
        Vec3d pivot = Vec3d.ofBottomCenter(pillar.base.up()).add(0, HEIGHT / 2.0, 0); // the spike's middle
        if (t == 0) {
            tearOut(world, pillar, pivot);
            return !pillar.pieces.isEmpty();
        }
        if (t <= LIFT + TURN + DROP + SINK && t % STEP != 0) {
            return true;
        }
        double lift, angle;
        if (t <= LIFT) {
            lift = LIFT_HEIGHT * CoppercaDisplays.easeOut(t / (double) LIFT);
            angle = 0;
        } else if (t <= LIFT + TURN) {
            lift = LIFT_HEIGHT;
            angle = Math.PI * CoppercaDisplays.smooth((t - LIFT) / (double) TURN);
        } else if (t <= LIFT + TURN + DROP) { // tip first back down, a block into the circle
            double drop = (t - LIFT - TURN) / (double) DROP;
            lift = LIFT_HEIGHT - (LIFT_HEIGHT + 1) * drop * drop;
            angle = Math.PI;
        } else if (t <= LIFT + TURN + DROP + SINK) { // the circle swallows it
            if (t == LIFT + TURN + DROP + STEP) {
                slam(world, pillar);
            }
            lift = -1 - (HEIGHT + 2) * (t - LIFT - TURN - DROP) / (double) SINK;
            angle = Math.PI;
        } else {
            pillar.pieces.forEach(piece -> CoppercaDisplays.discard(world, piece.id()));
            pillar.pieces.clear();
            return false;
        }
        Quaternionf rotation = new Quaternionf().rotationAxis((float) angle, pillar.axis);
        Vec3d at = pivot.add(0, lift, 0);
        for (Piece piece : pillar.pieces) {
            CoppercaDisplays.animate(world, piece.id(), new AffineTransformation(rotation.transform(new Vector3f(piece.offset())), rotation, null, null), STEP);
            CoppercaDisplays.move(world, piece.id(), at);
        }
        if (t == LIFT) {
            CoppercaDisplays.playSound(world, at, "minecraft:entity.evoker.prepare_wololo", 2F, 1.4F);
        }
        if (t > LIFT && t % 4 == 0) { // where it will land
            Vec3d ground = Vec3d.ofBottomCenter(pillar.base.up());
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, ground.x, ground.y + 0.2, ground.z, 40, RIPPLE / 2.0, 0.05, RIPPLE / 2.0, 0.01);
        }
        return true;
    }

    // The spike's blocks become displays around its middle (they'll turn over around it).
    private static void tearOut(ServerWorld world, Pillar pillar, Vec3d pivot) {
        BlockStateParticleEffect bits = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.PACKED_ICE.getDefaultState());
        for (BlockPos pos : pillar.frozen) {
            BlockState state = world.getBlockState(pos);
            if (!PupilArena.isIce(state)) {
                continue;
            }
            world.setBlockState(pos, Blocks.AIR.getDefaultState());
            Vector3f offset = new Vector3f((float) (pos.getX() - pivot.x), (float) (pos.getY() - pivot.y), (float) (pos.getZ() - pivot.z));
            pillar.pieces.add(new Piece(CoppercaDisplays.summonBlock(world, pivot, state, PupilBoss.FX_TAG,
                    new AffineTransformation(offset, null, null, null), STEP), offset, state));
            if (pos.getY() == pillar.base.getY() + 1 && world.getRandom().nextInt(2) == 0) {
                CoppercaDisplays.particle(world, bits, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.1);
            }
        }
        pillar.frozen.clear();
        double yaw = world.getRandom().nextDouble() * Math.PI;
        pillar.axis = new Vector3f((float) Math.cos(yaw), 0, (float) Math.sin(yaw));
        CoppercaDisplays.playSound(world, pivot, "minecraft:block.glass.break", 2F, 0.5F);
        CoppercaDisplays.playSound(world, pivot, "minecraft:entity.illusioner.cast_spell", 2F, 0.6F);
    }

    // It hits the circle tip first: an ice ripple spreads out from it, damage + launch for everyone on it (radius RIPPLE).
    private static void slam(ServerWorld world, Pillar pillar) {
        Vec3d ground = Vec3d.ofBottomCenter(pillar.base.up());
        RaverphalasRoar.popAround(world, pillar.base, RIPPLE);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, ground.x, ground.y + 0.5, ground.z, 60, RIPPLE / 2.0, 0.3, RIPPLE / 2.0, 0.15);
        CoppercaDisplays.playSound(world, ground, "minecraft:item.mace.smash_ground_heavy", 2.5F, 0.6F);
        CoppercaDisplays.playSound(world, ground, "minecraft:entity.player.hurt_freeze", 2.5F, 0.5F);
        Entity pupil = world.getEntity(pillar.pupil);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, ground, RIPPLE + 3)) {
            if (Math.hypot(player.getX() - ground.x, player.getZ() - ground.z) <= RIPPLE && Math.abs(player.getY() - ground.y) < 3) {
                player.damage(world, pupil instanceof LivingEntity living ? world.getDamageSources().mobAttack(living) : world.getDamageSources().magic(), DAMAGE);
                player.setVelocity(player.getVelocity().x, LAUNCH * 0.6, player.getVelocity().z);
                player.velocityModified = true;
            }
        }
    }

    private static void shatter(ServerWorld world, Pillar pillar) {
        pillar.water.forEach(id -> CoppercaDisplays.discard(world, id));
        pillar.water.clear();
        pillar.pieces.forEach(piece -> CoppercaDisplays.discard(world, piece.id()));
        pillar.pieces.clear();
        BlockStateParticleEffect bits = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.PACKED_ICE.getDefaultState());
        for (BlockPos pos : pillar.frozen) {
            if (PupilArena.isIce(world.getBlockState(pos))) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState());
                if (world.getRandom().nextInt(3) == 0) {
                    CoppercaDisplays.particle(world, bits, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.1);
                }
            }
        }
        if (!pillar.frozen.isEmpty()) {
            CoppercaDisplays.playSound(world, Vec3d.ofCenter(pillar.base.up(HEIGHT / 2)), "minecraft:block.glass.break", 1.5F, 0.7F);
        }
        pillar.frozen.clear();
    }

    // A standing spike's block here now belongs to the caller (the Illusioner's pillar and platforms): the spike leaves it when torn out.
    public static boolean release(ServerWorld world, BlockPos pos) {
        for (Pillar pillar : PILLARS.of(world)) {
            if (pillar.frozen.remove(pos)) {
                return true;
            }
        }
        return false;
    }

    // This Pupil's fight is over (death, reset): every spike shatters now.
    public static void clear(ServerWorld world, UUID pupil) {
        PILLARS.of(world).removeIf(pillar -> {
            if (pillar.pupil.equals(pupil)) {
                shatter(world, pillar);
                return true;
            }
            return false;
        });
    }
}
