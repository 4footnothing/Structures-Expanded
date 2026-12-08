package fourfootnothing.structuresexpanded.boss.copperca;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// Phase 3: white lines appear around each player (own block safe); 3s later copper rods drop down them (damage + Poison II 2s).
public class CoppercaSkyDrops {

    private static final int DROP_INTERVAL = 150;            // 7.5 seconds
    private static final int DROP_INTERVAL_PHASE_FOUR = 100; // 5 seconds
    private static final int WARN_TICKS = 60;
    private static final double DROP_HEIGHT = 8.0;
    private static final double FALL_SPEED = 1.2;
    private static final double HIT_RADIUS = 0.6;
    private static final float DAMAGE = 6.0F;
    private static final int POISON_TICKS = 40;
    private static final int POISON_LEVEL = 1;
    private static final String ROD_TAG = "copperca_sky_rod";
    private static final Vec3d DOWN = new Vec3d(0, -1, 0);

    private static class Column {
        static final Codec<Column> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("floor").forGetter(column -> column.floor),
                SavedList.UUIDS.fieldOf("hit").forGetter(column -> column.hit),
                Codec.DOUBLE.fieldOf("fallen").forGetter(column -> column.fallen),
                Codec.BOOL.fieldOf("done").forGetter(column -> column.done)
        ).apply(instance, (floor, hit, fallen, done) -> {
            Column column = new Column(floor); // its rod is made again as it goes on
            column.hit.addAll(hit);
            column.fallen = fallen;
            column.done = done;
            return column;
        }));

        final Vec3d floor;
        final Set<UUID> hit = new HashSet<>();
        UUID rodId;
        double fallen = 0.0;
        boolean done = false;

        Column(Vec3d floor) {
            this.floor = floor;
        }
    }

    private static class Drop {
        static final Codec<Drop> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.optionalFieldOf("owner").forGetter(drop -> Optional.ofNullable(drop.coppercaId)),
                Column.CODEC.listOf().fieldOf("columns").forGetter(drop -> drop.columns),
                Codec.INT.fieldOf("age").forGetter(drop -> drop.age),
                Codec.BOOL.fieldOf("fired").forGetter(drop -> drop.fired)
        ).apply(instance, (owner, columns, age, fired) -> {
            Drop drop = new Drop(owner.orElse(null));
            drop.columns.addAll(columns);
            drop.age = age;
            drop.fired = fired;
            return drop;
        }));

        UUID coppercaId; // null once his fight ended: it finishes on its own
        final List<Column> columns = new ArrayList<>();
        int age = 0;
        boolean fired = false;

        Drop(UUID coppercaId) {
            this.coppercaId = coppercaId;
        }
    }

    private static final Map<UUID, Integer> timers = new HashMap<>(); // Copperca -> ticks since last drop
    private static final SavedList<Drop> DROPS = new SavedList<>("copperca_sky_drops", Drop.CODEC); // saved: they wait while his fight is paused

    static {
        CoppercaDisplays.registerTag(ROD_TAG);
    }

    // Every tick for a Copperca in phase 3/4 (phase 4: every 5s, 5x5 around the player).
    static int left(LivingEntity copperca) {
        return (CoppercaOrbitEvents.isPhaseFour(copperca) ? DROP_INTERVAL_PHASE_FOUR : DROP_INTERVAL) - timers.getOrDefault(copperca.getUuid(), 0);
    }

    public static void tick(ServerWorld world, LivingEntity copperca) {
        boolean phaseFour = CoppercaOrbitEvents.isPhaseFour(copperca);
        int radius = phaseFour ? 2 : 1;
        int timer = timers.getOrDefault(copperca.getUuid(), 0) + 1;
        if (timer < (phaseFour ? DROP_INTERVAL_PHASE_FOUR : DROP_INTERVAL)) {
            timers.put(copperca.getUuid(), timer);
            return;
        }
        timers.put(copperca.getUuid(), 0);

        BlockBox area = CoppercaTempleRestore.getTempleArea(world, copperca).expand(2);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!CoppercaDisplays.isFighter(player) || !area.contains(player.getBlockPos())) {
                continue;
            }
            Drop drop = new Drop(copperca.getUuid());
            BlockPos centre = player.getBlockPos();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    double x = centre.getX() + dx + 0.5;
                    double z = centre.getZ() + dz + 0.5;
                    // Lines start on the ground, even if the player is jumping.
                    drop.columns.add(new Column(new Vec3d(x, floorY(world, x, player.getY(), z), z)));
                }
            }
            DROPS.of(world).add(drop);
            CoppercaDisplays.playSound(world, player.getPos(), "minecraft:block.trial_spawner.about_to_spawn_item", 1.0F, 1.4F);
        }
    }

    // Every tick per world: draws lines and moves rods.
    public static void worldTick(ServerWorld world) {
        Iterator<Drop> iterator = DROPS.of(world).iterator();
        while (iterator.hasNext()) {
            Drop drop = iterator.next();
            if (drop.coppercaId != null && SavedList.waits(world, drop.coppercaId)) {
                continue;
            }
            drop.age++;

            // Warning: white lines.
            if (!drop.fired) {
                if (drop.age % CoppercaDisplays.STATIC_FX_INTERVAL == 0) {
                    for (Column column : drop.columns) {
                        for (double y = 0.1; y <= DROP_HEIGHT; y += 0.5) {
                            CoppercaDisplays.particle(world, CoppercaDisplays.WHITE_DUST, column.floor.x, column.floor.y + y, column.floor.z);
                        }
                    }
                }
                if (drop.age >= WARN_TICKS) {
                    drop.fired = true;
                    for (Column column : drop.columns) {
                        column.rodId = CoppercaDisplays.summonRod(world, column.floor.add(0, DROP_HEIGHT, 0), DOWN, ROD_TAG);
                    }
                    CoppercaDisplays.playSound(world, drop.columns.get(0).floor.add(0, DROP_HEIGHT, 0), "minecraft:block.copper.place", 1.0F, 0.8F);
                }
                continue;
            }

            // Rods falling.
            boolean anyFalling = false;
            for (Column column : drop.columns) {
                if (column.done) {
                    continue;
                }
                anyFalling = true;
                if (column.rodId == null) { // read from a save
                    column.rodId = CoppercaDisplays.summonRod(world, column.floor.add(0, DROP_HEIGHT - column.fallen, 0), DOWN, ROD_TAG);
                }
                double step = Math.min(FALL_SPEED, DROP_HEIGHT - column.fallen);
                Vec3d from = column.floor.add(0, DROP_HEIGHT - column.fallen, 0);
                column.fallen += step;
                Vec3d to = column.floor.add(0, DROP_HEIGHT - column.fallen, 0);
                for (double y = to.y; y <= from.y; y += 0.3) {
                    CoppercaDisplays.particle(world, CoppercaDisplays.COPPER_DUST, to.x, y, to.z);
                }
                CoppercaDisplays.move(world, column.rodId, to);
                hitPlayers(world, drop, column, from, to);
                if (column.fallen >= DROP_HEIGHT - 1.0E-3) {
                    column.done = true;
                    CoppercaDisplays.discard(world, column.rodId);
                    CoppercaDisplays.particle(world, ParticleTypes.ELECTRIC_SPARK, to.x, to.y + 0.2, to.z, 8, 0.15, 0.1, 0.15, 0.05);
                    CoppercaDisplays.playSound(world, to, "minecraft:block.copper.break", 0.7F, 1.2F);
                }
            }
            if (!anyFalling) {
                iterator.remove();
            }
        }
    }

    // His fight ended: drops under way finish on their own.
    public static void clear(ServerWorld world, UUID coppercaId) {
        timers.remove(coppercaId);
        DROPS.of(world).stream().filter(drop -> coppercaId.equals(drop.coppercaId)).forEach(drop -> drop.coppercaId = null);
    }

    // He unloaded: his drops wait for him (saved).
    static void forget(UUID coppercaId) {
        timers.remove(coppercaId);
    }

    static int timer(UUID coppercaId) {
        return timers.getOrDefault(coppercaId, 0);
    }

    static void load(UUID coppercaId, int timer) {
        timers.put(coppercaId, timer);
    }

    static void register() {
        // loads the class at startup: saved drops are read with the world
    }

    static void clearAll() {
        timers.clear();
    }

    // Top of the first solid block at or below y (up to 6 down).
    private static double floorY(ServerWorld world, double x, double y, double z) {
        BlockPos start = BlockPos.ofFloored(x, y, z);
        for (int i = 0; i <= 6; i++) {
            BlockPos pos = start.down(i);
            VoxelShape shape = world.getBlockState(pos).getCollisionShape(world, pos);
            if (!shape.isEmpty()) {
                double top = pos.getY() + shape.getMax(Direction.Axis.Y);
                if (top <= y + 0.01) {
                    return top;
                }
            }
        }
        return y;
    }

    private static void hitPlayers(ServerWorld world, Drop drop, Column column, Vec3d from, Vec3d to) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!CoppercaDisplays.isFighter(player) || column.hit.contains(player.getUuid())) {
                continue;
            }
            double dx = player.getX() - column.floor.x;
            double dz = player.getZ() - column.floor.z;
            if (dx * dx + dz * dz > HIT_RADIUS * HIT_RADIUS) {
                continue;
            }
            // Rod passed through the player's body this tick?
            if (to.y > player.getY() + player.getHeight() || from.y < player.getY()) {
                continue;
            }
            column.hit.add(player.getUuid());
            Entity copperca = drop.coppercaId == null ? null : world.getEntity(drop.coppercaId);
            DamageSource source = copperca instanceof LivingEntity living ? world.getDamageSources().mobAttack(living) : world.getDamageSources().magic();
            player.damage(world, source, DAMAGE);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, POISON_TICKS, POISON_LEVEL));
        }
    }
}
