package fourfootnothing.structuresexpanded.boss.pupil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// Phases 2-3 of the Illusioner's Pupil, every 10s (like Copperca's falling rods): pale lines rise on the 8 blocks around each
// player (their own block is safe), 3s later ice blocks drop down them (damage + Slowness I). Saved with the world (falling blocks made again).
public final class PupilIceRain {

    private static final int WARN_TICKS = 60;
    private static final double DROP_HEIGHT = 8, FALL_SPEED = 1.2, HIT_RADIUS = 0.6;
    private static final float DAMAGE = 6, BLOCK_SIZE = 0.8F;
    private static final int SLOW_TICKS = 60;
    private static final DustParticleEffect MARK = CoppercaDisplays.dust(0xD6F1FF, 0.9F);
    private static final BlockStateParticleEffect BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.PACKED_ICE.getDefaultState());

    private static final class Column {
        static final Codec<Column> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("floor").forGetter(c -> c.floor),
                Uuids.INT_STREAM_CODEC.listOf().xmap(list -> (Set<UUID>) new HashSet<>(list), List::copyOf).fieldOf("hit").forGetter(c -> c.hit),
                Codec.DOUBLE.fieldOf("fallen").forGetter(c -> c.fallen),
                Codec.BOOL.fieldOf("done").forGetter(c -> c.done)
        ).apply(instance, (floor, hit, fallen, done) -> {
            Column c = new Column(floor);
            c.hit.addAll(hit);
            c.fallen = fallen;
            c.done = done;
            return c;
        }));

        final Vec3d floor;
        final Set<UUID> hit = new HashSet<>();
        UUID block;
        double fallen;
        boolean done;

        Column(Vec3d floor) {
            this.floor = floor;
        }
    }

    private static final class Drop {
        static final Codec<Drop> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("pupil").forGetter(d -> d.pupil),
                Column.CODEC.listOf().fieldOf("columns").forGetter(d -> d.columns),
                Codec.INT.fieldOf("age").forGetter(d -> d.age)
        ).apply(instance, (pupil, columns, age) -> {
            Drop d = new Drop(pupil);
            d.columns.addAll(columns);
            d.age = age;
            d.loaded = true;
            return d;
        }));

        final UUID pupil;
        final List<Column> columns = new ArrayList<>();
        int age;
        boolean loaded; // read from a save: its falling blocks are made again

        Drop(UUID pupil) {
            this.pupil = pupil;
        }
    }

    private static final SavedList<Drop> DROPS = new SavedList<>("pupil_ice_rain", Drop.CODEC);

    static void register() { // loads the saved list's type at startup
    }

    static void start(ServerWorld world, LivingEntity pupil, PupilArena arena) {
        for (ServerPlayerEntity player : StructureBosses.fighters(world, arena.centre, arena.radius + 4)) {
            Drop drop = new Drop(pupil.getUuid());
            BlockPos centre = player.getBlockPos();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0) {
                        double x = centre.getX() + dx + 0.5, z = centre.getZ() + dz + 0.5;
                        drop.columns.add(new Column(new Vec3d(x, floorY(world, x, player.getY(), z), z)));
                    }
                }
            }
            DROPS.of(world).add(drop);
            CoppercaDisplays.playSound(world, player.getPos(), "minecraft:block.powder_snow.place", 1.5F, 0.6F);
        }
    }

    // Ice drops on these floor spots (the Illusioner's hail), each with its own warning line.
    public static void rain(ServerWorld world, LivingEntity owner, List<Vec3d> floors) {
        Drop drop = new Drop(owner.getUuid());
        floors.forEach(floor -> drop.columns.add(new Column(floor)));
        DROPS.of(world).add(drop);
    }

    static void tick(ServerWorld world) {
        Iterator<Drop> it = DROPS.of(world).iterator();
        while (it.hasNext()) {
            Drop drop = it.next();
            if (SavedList.waits(world, drop.pupil)) {
                continue;
            }
            if (drop.loaded) {
                drop.loaded = false;
                drop.columns.stream().filter(column -> drop.age >= WARN_TICKS && !column.done).forEach(column -> column.block = block(world,
                        column.floor.add(0, DROP_HEIGHT - column.fallen + BLOCK_SIZE / 2, 0)));
            }
            int age = ++drop.age;
            if (age < WARN_TICKS) {
                if (age % CoppercaDisplays.STATIC_FX_INTERVAL == 0) {
                    for (Column column : drop.columns) {
                        for (double y = 0.1; y <= DROP_HEIGHT; y += 0.5) {
                            CoppercaDisplays.particle(world, MARK, column.floor.x, column.floor.y + y, column.floor.z);
                        }
                    }
                }
                continue;
            }
            if (age == WARN_TICKS) {
                for (Column column : drop.columns) {
                    column.block = block(world, column.floor.add(0, DROP_HEIGHT, 0));
                }
                CoppercaDisplays.playSound(world, drop.columns.getFirst().floor.add(0, DROP_HEIGHT, 0), "minecraft:block.glass.place", 1F, 0.7F);
            }
            boolean falling = false;
            for (Column column : drop.columns) {
                if (column.done) {
                    continue;
                }
                falling = true;
                Vec3d from = column.floor.add(0, DROP_HEIGHT - column.fallen, 0);
                column.fallen = Math.min(DROP_HEIGHT, column.fallen + FALL_SPEED);
                Vec3d to = column.floor.add(0, DROP_HEIGHT - column.fallen, 0);
                CoppercaDisplays.move(world, column.block, to.add(0, BLOCK_SIZE / 2, 0));
                hitPlayers(world, drop, column, from, to);
                if (column.fallen >= DROP_HEIGHT) {
                    column.done = true;
                    CoppercaDisplays.discard(world, column.block);
                    CoppercaDisplays.particle(world, BITS, to.x, to.y + 0.3, to.z, 6, 0.2, 0.1, 0.2, 0.1);
                    CoppercaDisplays.playSound(world, to, "minecraft:block.glass.break", 0.6F, 1.3F);
                }
            }
            if (!falling) {
                it.remove();
            }
        }
    }

    private static UUID block(ServerWorld world, Vec3d at) {
        return CoppercaDisplays.summonBlock(world, at, Blocks.PACKED_ICE.getDefaultState(), PupilBoss.FX_TAG,
                CoppercaDisplays.transform(new float[] {BLOCK_SIZE, BLOCK_SIZE, BLOCK_SIZE}, CoppercaDisplays.centred(BLOCK_SIZE, 0), 0), 1);
    }

    public static void clear(ServerWorld world, UUID pupil) {
        DROPS.of(world).removeIf(drop -> {
            if (drop.pupil.equals(pupil)) {
                drop.columns.forEach(column -> CoppercaDisplays.discard(world, column.block));
                return true;
            }
            return false;
        });
    }

    private static void hitPlayers(ServerWorld world, Drop drop, Column column, Vec3d from, Vec3d to) {
        for (ServerPlayerEntity player : world.getPlayers(CoppercaDisplays::isFighter)) {
            double dx = player.getX() - column.floor.x, dz = player.getZ() - column.floor.z;
            if (column.hit.contains(player.getUuid()) || dx * dx + dz * dz > HIT_RADIUS * HIT_RADIUS
                    || to.y > player.getY() + player.getHeight() || from.y < player.getY()) {
                continue;
            }
            column.hit.add(player.getUuid());
            Entity pupil = world.getEntity(drop.pupil);
            player.damage(world, pupil instanceof LivingEntity living ? world.getDamageSources().mobAttack(living) : world.getDamageSources().magic(), DAMAGE);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, SLOW_TICKS, 0));
        }
    }

    // Top of the first solid block at or below y (up to 6 down).
    private static double floorY(ServerWorld world, double x, double y, double z) {
        BlockPos start = BlockPos.ofFloored(x, y, z);
        for (int i = 0; i <= 6; i++) {
            BlockPos pos = start.down(i);
            VoxelShape shape = world.getBlockState(pos).getCollisionShape(world, pos);
            if (!shape.isEmpty() && pos.getY() + shape.getMax(Direction.Axis.Y) <= y + 0.01) {
                return pos.getY() + shape.getMax(Direction.Axis.Y);
            }
        }
        return y;
    }
}
