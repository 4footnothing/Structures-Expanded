package fourfootnothing.structuresexpanded.boss.copperca;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// Phase 3: ring of 10 lightning rods around Copperca. Each rod arrow uses one; when empty, rods return one per 0.5s after 2s.
public class CoppercaRodRing {

    public static final int MAX_RODS = 10;

    private static final String DISPLAY_TAG = "copperca_ring_rod";
    private static final double RADIUS = 1.6;
    private static final double HEIGHT = 1.1;
    private static final double SPIN_SPEED = 0.05;
    private static final float ROD_SCALE = 0.75F;
    private static final int RECHARGE_DELAY = 40;
    private static final int RECHARGE_INTERVAL = 10;
    private static final String RECHARGE_SOUND = "minecraft:block.note_block.chime";
    private static final double BARRIER_RADIUS = RADIUS + 0.6;
    private static final double BARRIER_KNOCKBACK = 0.33;
    private static final double BARRIER_LIFT = 0.105;
    private static final float BARRIER_DAMAGE = 3.0F;
    private static final int BARRIER_SOUND_COOLDOWN = 10;
    private static final int WAVE_TICKS = 8;
    private static final int WAVE_COOLDOWN = 10;
    private static final DustParticleEffect WAVE_DUST = CoppercaDisplays.dust(CoppercaDisplays.COPPER, 1.3F);
    private static final double[] WAVE_HEIGHTS = {HEIGHT - 0.6, HEIGHT, HEIGHT + 0.6};
    // Upright rod, centred on the display position.
    private static final AffineTransformation ROD_TRANSFORM = CoppercaDisplays.transform(
            new float[] {ROD_SCALE, ROD_SCALE, ROD_SCALE}, new float[] {-ROD_SCALE / 2, -ROD_SCALE / 2, -ROD_SCALE / 2}, 0.0);

    private static class Wave {
        final ServerWorld world;
        final UUID coppercaId;
        int age = 0;

        Wave(ServerWorld world, UUID coppercaId) {
            this.world = world;
            this.coppercaId = coppercaId;
        }
    }

    static class Ring {
        static final Codec<Ring> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.listOf().fieldOf("ints").forGetter(ring -> List.of(ring.count, ring.recharging ? 1 : 0, ring.rechargeTimer)),
                Codec.DOUBLE.fieldOf("angle").forGetter(ring -> ring.angle)
        ).apply(instance, (ints, angle) -> {
            Ring ring = new Ring(null);
            ring.count = ints.get(0);
            ring.recharging = ints.get(1) == 1;
            ring.rechargeTimer = ints.get(2);
            ring.angle = angle;
            return ring;
        }));

        ServerWorld world;
        final UUID[] rods = new UUID[MAX_RODS];
        int count = 0;
        boolean recharging = false;
        int rechargeTimer = 0;
        long lastShot = 0;
        double angle = 0.0;

        Ring(ServerWorld world) {
            this.world = world;
        }
    }

    private static final List<Wave> waves = new ArrayList<>();
    private static final Map<UUID, Long> lastWave = new HashMap<>();         // Copperca -> tick of his last wave
    private static final Map<UUID, Long> lastBarrierSound = new HashMap<>(); // player -> tick of last barrier zap
    private static final Map<UUID, Ring> rings = new HashMap<>();            // Copperca -> his ring

    static {
        CoppercaDisplays.registerTag(DISPLAY_TAG);
    }

    public static boolean has(UUID coppercaId) {
        return rings.containsKey(coppercaId);
    }

    static Optional<Ring> save(UUID id) {
        return Optional.ofNullable(rings.get(id));
    }

    // A saved ring: its rods made again where they were.
    static void load(ServerWorld world, LivingEntity copperca, Ring ring) {
        int count = ring.count;
        ring.world = world;
        ring.count = 0;
        rings.put(copperca.getUuid(), ring);
        for (int i = 0; i < count; i++) {
            spawnRod(world, copperca, null, 1.0F);
        }
    }

    // Empty ring; the phase 3 animation adds the rods one by one.
    public static void begin(ServerWorld world, LivingEntity copperca) {
        remove(world, copperca.getUuid());
        rings.put(copperca.getUuid(), new Ring(world));
    }

    // Full ring instantly and silently.
    public static void createFull(ServerWorld world, LivingEntity copperca) {
        begin(world, copperca);
        for (int i = 0; i < MAX_RODS; i++) {
            spawnRod(world, copperca, null, 1.0F);
        }
    }

    // Adds one rod; sound may be null for silent.
    public static void spawnRod(ServerWorld world, LivingEntity copperca, String sound, float pitch) {
        Ring ring = rings.get(copperca.getUuid());
        if (ring == null || ring.count >= MAX_RODS) {
            return;
        }
        Vec3d pos = slotPos(copperca, ring, ring.count);
        ring.rods[ring.count++] = CoppercaDisplays.summonBlock(world, pos, Blocks.LIGHTNING_ROD.getDefaultState(), DISPLAY_TAG, ROD_TRANSFORM, 2);
        if (sound != null) {
            CoppercaDisplays.playSound(world, pos, sound, 1.0F, pitch);
            CoppercaDisplays.particle(world, ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 6, 0.15, 0.3, 0.15, 0.02);
        }
    }

    // False while Copperca is in phase 3 with no rods or recharging.
    public static boolean canShoot(LivingEntity entity) {
        if (!CoppercaOrbitEvents.isPhaseThree(entity)) {
            return true;
        }
        Ring ring = rings.get(entity.getUuid());
        return ring == null || (ring.count > 0 && !ring.recharging);
    }

    // Removes one rod (Copperca fired a rod arrow).
    public static void consumeRod(LivingEntity copperca) {
        Ring ring = rings.get(copperca.getUuid());
        if (ring == null || ring.count <= 0 || ring.recharging) {
            return;
        }
        ring.count--;
        ring.lastShot = ring.world.getServer().getTicks();
        UUID id = ring.rods[ring.count];
        ring.rods[ring.count] = null;
        Entity display = ring.world.getEntity(id);
        if (display != null) {
            CoppercaDisplays.particle(ring.world, ParticleTypes.ELECTRIC_SPARK, display.getX(), display.getY(), display.getZ(), 8, 0.15, 0.3, 0.15, 0.05);
        }
        CoppercaDisplays.discard(ring.world, id);
        if (ring.count == 0) {
            ring.recharging = true;
            ring.rechargeTimer = 0;
        }
    }

    public static void remove(ServerWorld world, UUID coppercaId) {
        Ring ring = rings.remove(coppercaId);
        if (ring != null) {
            discardAll(ring);
        }
    }

    public static void tick(ServerWorld world) {
        Iterator<Map.Entry<UUID, Ring>> iterator = rings.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Ring> entry = iterator.next();
            Ring ring = entry.getValue();
            if (ring.world != world) {
                continue;
            }
            // Copperca died or was unloaded.
            if (!(world.getEntity(entry.getKey()) instanceof LivingEntity copperca) || !copperca.isAlive()) {
                discardAll(ring);
                iterator.remove();
                continue;
            }
            if (BossSaves.isPaused(entry.getKey())) {
                continue; // his fight waits for its players
            }
            tickShooting(world, copperca, ring);

            // Spin the ring around him.
            ring.angle += SPIN_SPEED;
            for (int i = 0; i < ring.count; i++) {
                CoppercaDisplays.move(world, ring.rods[i], slotPos(copperca, ring, i));
            }
            // Rods act as a wall while any are up.
            if (ring.count > 0) {
                pushPlayersOut(world, copperca);
            }
            // Out of rods / recharging: stop him drawing his bow.
            if (!canShoot(copperca) && copperca.isUsingItem()) {
                copperca.clearActiveItem();
            }
            // Recharge: wait 2s, then one rod every 0.5s with a rising note.
            if (ring.recharging) {
                ring.rechargeTimer++;
                int t = ring.rechargeTimer - RECHARGE_DELAY;
                if (t >= 0 && t % RECHARGE_INTERVAL == 0 && ring.count < MAX_RODS) {
                    spawnRod(world, copperca, RECHARGE_SOUND, notePitch(ring.count));
                }
                if (ring.count >= MAX_RODS) {
                    ring.recharging = false;
                }
            }
        }
        tickWaves(world);
    }

    // Faster shooting: vanilla is a 20 tick draw + wait (60 ticks Normal, 40 Hard). Phase 3 = 1.5x, phase 4 = 2.5x.
    private static void tickShooting(ServerWorld world, LivingEntity copperca, Ring ring) {
        if (!(copperca instanceof MobEntity mob) || !CoppercaOrbitEvents.isPhaseThree(copperca)) {
            return;
        }
        double speed = CoppercaOrbitEvents.isPhaseFour(copperca) ? 2.5 : 1.5;
        int cycle = (int) Math.round((world.getDifficulty() == Difficulty.HARD ? 40 : 60) / speed);
        int draw = Math.min(20, cycle);
        // Set every tick: vanilla resets the interval whenever his gear changes.
        if (copperca instanceof CoppercaBowAccess bow) {
            bow.structuresexpanded$setBowAttackInterval(Math.max(1, cycle - draw));
        }
        // Fire early when the draw has to be shorter than vanilla's 20 ticks.
        if (draw < 20
                && canShoot(copperca)
                && mob.getTarget() instanceof PlayerEntity target && mob.canSee(target)
                && mob.isHolding(Items.BOW)
                && mob.isUsingItem() && mob.getItemUseTime() >= draw
                && copperca instanceof RangedAttackMob archer) {
            int useTime = mob.getItemUseTime();
            mob.clearActiveItem();
            archer.shootAt(target, BowItem.getPullProgress(useTime));
        }
    }

    // Copper rings spreading out from Copperca when he pushes a player back.
    private static void tickWaves(ServerWorld world) {
        Iterator<Wave> iterator = waves.iterator();
        while (iterator.hasNext()) {
            Wave wave = iterator.next();
            if (wave.world != world) {
                continue;
            }
            Entity owner = world.getEntity(wave.coppercaId);
            if (owner == null || wave.age > WAVE_TICKS) {
                iterator.remove();
                continue;
            }
            double radius = 0.6 + (BARRIER_RADIUS + 1.5 - 0.6) * CoppercaDisplays.easeOut(wave.age / (double) WAVE_TICKS);
            int points = Math.max(16, (int) (radius * 10));
            for (double dy : WAVE_HEIGHTS) {
                for (int i = 0; i < points; i++) {
                    double angle = i * (2 * Math.PI / points);
                    CoppercaDisplays.particle(world, WAVE_DUST, owner.getX() + Math.cos(angle) * radius, owner.getY() + dy, owner.getZ() + Math.sin(angle) * radius);
                }
            }
            wave.age++;
        }
    }

    // Force field: players inside the ring are pushed out and hurt.
    private static void pushPlayersOut(ServerWorld world, LivingEntity copperca) {
        long now = world.getServer().getTicks();
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!CoppercaDisplays.isFighter(player)) {
                continue;
            }
            double dy = player.getY() - copperca.getY();
            if (dy < -2.0 || dy > HEIGHT + 2.5) {
                continue;
            }
            double dx = player.getX() - copperca.getX();
            double dz = player.getZ() - copperca.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > BARRIER_RADIUS) {
                continue;
            }
            if (dist < 1.0E-3) { // standing exactly on him: push back the way they came
                Vec3d look = player.getRotationVector();
                dx = -look.x;
                dz = -look.z;
                dist = Math.max(1.0E-3, Math.sqrt(dx * dx + dz * dz));
            }
            double nx = dx / dist;
            double nz = dz / dist;
            player.setVelocity(nx * BARRIER_KNOCKBACK, BARRIER_LIFT, nz * BARRIER_KNOCKBACK);
            player.velocityModified = true;

            // Damage, zap and sparks at most every 10 ticks per player.
            Long last = lastBarrierSound.get(player.getUuid());
            if (last != null && now - last < BARRIER_SOUND_COOLDOWN) {
                continue;
            }
            lastBarrierSound.put(player.getUuid(), now);
            player.damage(world, world.getDamageSources().mobAttack(copperca), BARRIER_DAMAGE);
            Vec3d hit = copperca.getPos().add(nx * RADIUS, HEIGHT, nz * RADIUS);
            CoppercaDisplays.particle(world, ParticleTypes.ELECTRIC_SPARK, hit.x, hit.y, hit.z, 12, 0.2, 0.4, 0.2, 0.1);
            CoppercaDisplays.playSound(world, hit, "minecraft:block.copper_bulb.turn_on", 1.0F, 1.6F);
            Long waveTick = lastWave.get(copperca.getUuid());
            if (waveTick == null || now - waveTick >= WAVE_COOLDOWN) {
                lastWave.put(copperca.getUuid(), now);
                waves.add(new Wave(world, copperca.getUuid()));
                CoppercaDisplays.playSound(world, copperca.getPos(), "minecraft:block.copper_grate.break", 1.0F, 0.7F);
            }
        }
    }

    private static Vec3d slotPos(LivingEntity copperca, Ring ring, int index) {
        double angle = ring.angle + index * (2 * Math.PI / MAX_RODS);
        return copperca.getPos().add(Math.cos(angle) * RADIUS, HEIGHT, Math.sin(angle) * RADIUS);
    }

    // Rod 1 = lowest note, rod 10 = highest (two octaves).
    private static float notePitch(int index) {
        long semitone = Math.round(index * 24.0 / (MAX_RODS - 1));
        return (float) Math.pow(2.0, (semitone - 12) / 12.0);
    }

    private static void discardAll(Ring ring) {
        for (UUID id : ring.rods) {
            CoppercaDisplays.discard(ring.world, id);
        }
    }

    // Server stopping: nothing kept for the next world (entries hold the old world, which would stay in memory).
    public static void clearAll() {
        waves.clear();
        lastWave.clear();
        lastBarrierSound.clear();
        rings.clear();
    }
}
