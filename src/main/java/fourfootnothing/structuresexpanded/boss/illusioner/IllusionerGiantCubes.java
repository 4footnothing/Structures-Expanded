package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Phases 2-3: 10 giant ice cubes join an orbit round the arena one by one (ice gathers from all round, then each spins up out of it
// with a flash), then slam down one
// by one on players (a ring shows where), popping the floor round them. Phase 3: each bursts into small cubes flying out.
// All 10 gone: they come back one by one. Phase 4 breaks the orbit (IllusionerArms takes their places on the rim). The ring is saved
// in its fight (cubes made again), thrown cubes and shards are saved throws.
final class IllusionerGiantCubes {

    static final int COUNT = 10;
    private static final int GATHER = 12, GROW = 10; // ticks: ice gathering before a cube appears, the cube growing
    private static final int JOIN = 20, WAIT = 40, FIRE = 16, REST = 100; // ticks: between joins, before the first shot, between shots, after the last
    private static final double ORBIT_OUT = 5, HEIGHT = 9, SPIN = 0.012, GRAVITY = 0.06;
    private static final float SIZE = 3F, SHARD_SIZE = 0.8F, DAMAGE = 10, SHARD_DAMAGE = 4;
    private static final double SMASH_RADIUS = 3.5;
    private static final int POP_RADIUS = 5, SHARDS = 6, WARNING_POINTS = 24;
    private static final BlockState[] STATES = {Blocks.BLUE_ICE.getDefaultState(), Blocks.PACKED_ICE.getDefaultState()};
    private static final DustParticleEffect WARN = CoppercaDisplays.dust(0x7FD4FF, 1.4F);

    static final class Ring {
        static final Codec<Ring> CODEC = Codec.INT_STREAM.xmap(stream -> {
            int[] v = stream.toArray();
            Ring ring = new Ring();
            if (v.length == 4) {
                ring.loaded = v[0];
                ring.age = v[1];
                ring.fired = v[2];
                ring.wait = v[3];
            }
            return ring;
        }, ring -> java.util.stream.IntStream.of(ring.cubes.size(), ring.age, ring.fired, ring.wait));

        final List<UUID> cubes = new ArrayList<>(); // orbiting, in join order
        int age, fired, wait;
        int loaded; // read from a save: this many cubes are made again
    }

    // Kinds of saved throws: a giant cube (data: shatter), one of its shards.
    private static final BossProjectiles.Kind CUBE = BossProjectiles.kind("illusioner_giant_cube", (world, owner, player, impact, data) -> {
    }, (world, owner, impact, data) -> smash(world, owner, impact, data.getBoolean("shatter", false)));
    private static final BossProjectiles.Kind SHARD = BossProjectiles.kind("illusioner_cube_shard",
            (world, owner, player, impact, data) -> player.damage(world, source(world, owner), SHARD_DAMAGE),
            (world, owner, impact, data) -> CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, STATES[1]), impact.x, impact.y + 0.2, impact.z, 12, 0.3, 0.2, 0.3, 0.1));

    static void register() { // loads the throw kinds at startup
    }

    // A ring read from a save: its orbiting cubes again.
    private static void restore(ServerWorld world, PupilArena arena, Ring ring) {
        for (int i = 0; i < ring.loaded; i++) {
            ring.cubes.add(BossProjectiles.summonBlock(world, spot(arena, ring, i + ring.fired), STATES[(i + ring.fired) % 2], SIZE));
        }
        ring.loaded = 0;
    }

    static Ring create() {
        return new Ring();
    }

    // Where cube i of the orbit is now.
    private static Vec3d spot(PupilArena arena, Ring ring, int i) {
        double angle = ring.age * SPIN + i * 2 * Math.PI / COUNT;
        return arena.centre.add(Math.cos(angle) * (arena.radius + ORBIT_OUT), HEIGHT - 1 + Math.sin(ring.age * 0.05 + i) * 0.8, Math.sin(angle) * (arena.radius + ORBIT_OUT));
    }

    static void tick(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, boolean shatter) {
        Ring ring = fight.cubes;
        PupilArena arena = fight.arena;
        if (ring.loaded > 0) {
            restore(world, arena, ring);
        }
        ring.age++;
        if (ring.wait > 0) {
            ring.wait--;
            return;
        }
        int joined = ring.fired + ring.cubes.size();
        if (joined < COUNT && ring.age % JOIN >= JOIN - GATHER) { // ice gathers where the next one appears
            gather(world, spot(arena, ring, ring.cubes.size()), (ring.age % JOIN - (JOIN - GATHER)) / (double) GATHER);
        }
        if (joined < COUNT && ring.age % JOIN == 0 && ring.age > 0) { // the next one spins up out of it and joins the orbit
            Vec3d at = spot(arena, ring, ring.cubes.size());
            UUID cube = BossProjectiles.summonBlock(world, at, STATES[ring.cubes.size() % 2], 0.1F);
            CoppercaDisplays.animate(world, cube, BossProjectiles.spinTransform(SIZE, (float) Math.PI * 2, true), GROW);
            ring.cubes.add(cube);
            flash(world, at);
        }
        for (int i = 0; i < ring.cubes.size(); i++) { // every tick: displays glide one tick per move, so every other tick stuttered
            CoppercaDisplays.move(world, ring.cubes.get(i), spot(arena, ring, i + ring.fired));
        }
        if (joined >= COUNT && !ring.cubes.isEmpty() && ring.age % FIRE == 0 && ring.age >= COUNT * JOIN + WAIT) {
            List<ServerPlayerEntity> players = IllusionerBoss.fighters(world, fight);
            if (!players.isEmpty()) {
                fire(world, boss, arena, ring, players.get(world.getRandom().nextInt(players.size())), shatter);
            }
        }
        if (joined >= COUNT && ring.cubes.isEmpty()) { // all thrown: a break, then they come back
            ring.fired = 0;
            ring.age = 0;
            ring.wait = REST;
        }
    }

    // The first orbiting cube flies at a player's feet; a ring marks the spot while it's in the air.
    private static void fire(ServerWorld world, MobEntity boss, PupilArena arena, Ring ring, ServerPlayerEntity player, boolean shatter) {
        UUID cube = ring.cubes.removeFirst();
        Vec3d from = spot(arena, ring, ring.fired++);
        Vec3d to = arena.surface(player.getX(), player.getZ());
        int ticks = BossProjectiles.flightTicks(from, to, 1.4, 18, 40);
        for (int i = 0; i < WARNING_POINTS; i++) {
            double angle = i * 2 * Math.PI / WARNING_POINTS;
            CoppercaDisplays.particle(world, WARN, to.x + Math.cos(angle) * SMASH_RADIUS, to.y + 0.2, to.z + Math.sin(angle) * SMASH_RADIUS, 3, 0.05, 0.3, 0.05, 0);
        }
        CoppercaDisplays.playSound(world, from, "minecraft:entity.firework_rocket.large_blast", 3F, 0.5F);
        launch(world, boss, cube, SIZE, 0.12F, from, BossProjectiles.aim(from, to, ticks, GRAVITY), shatter);
    }

    // A giant cube thrown (also phase 5's thrown block, IllusionerThrow): smashes where it lands.
    static void launch(ServerWorld world, Entity owner, UUID cube, float size, float spin, Vec3d from, Vec3d velocity, boolean shatter) {
        NbtCompound data = new NbtCompound();
        data.putBoolean("shatter", shatter);
        BossProjectiles.launch(world, CUBE, owner, data, cube, size, spin, from, velocity, GRAVITY, false);
    }

    // Everyone close is hit and the floor bounces; phase 3 cubes (and phase 5's thrown block, IllusionerArms) burst into small ones.
    static void smash(ServerWorld world, @Nullable Entity owner, Vec3d at, boolean shatter) {
        BlockPos ground = BlockPos.ofFloored(at.x, at.y - 0.5, at.z);
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, STATES[0]), at.x, at.y + 0.5, at.z, 50, 1.5, 0.5, 1.5, 0.2);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 0.5, at.z, 40, 2, 0.4, 2, 0.15);
        CoppercaDisplays.playSound(world, at, "minecraft:item.mace.smash_ground_heavy", 3F, 0.6F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 3F, 0.5F);
        RaverphalasRoar.popAround(world, ground, POP_RADIUS);
        for (ServerPlayerEntity player : fourfootnothing.structuresexpanded.boss.StructureBosses.fighters(world, at, SMASH_RADIUS)) {
            player.damage(world, source(world, owner), DAMAGE);
        }
        CoppercaGuards.shake(world, at, 8, 0.5F);
        if (!shatter) {
            return;
        }
        Random random = world.getRandom();
        for (int i = 0; i < SHARDS; i++) {
            double angle = i * 2 * Math.PI / SHARDS + random.nextDouble() * 0.5;
            Vec3d from = at.add(0, 1, 0), velocity = new Vec3d(Math.cos(angle) * 0.45, 0.45 + random.nextDouble() * 0.25, Math.sin(angle) * 0.45);
            UUID shard = BossProjectiles.summonBlock(world, from, STATES[i % 2], SHARD_SIZE);
            BossProjectiles.launch(world, SHARD, owner, new NbtCompound(), shard, SHARD_SIZE, 0.3F, from, velocity, GRAVITY, false);
        }
    }

    // Ice drawn in from all round to a point (progress 0 -> 1: closer and denser).
    static void gather(ServerWorld world, Vec3d at, double progress) {
        Random random = world.getRandom();
        double reach = 6 - progress * 4;
        for (int i = 0; i < 8; i++) {
            Vec3d dir = new Vec3d(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            Vec3d from = at.add(dir.multiply(reach));
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, from.x, from.y, from.z, 0, -dir.x, -dir.y, -dir.z, 0.35);
            CoppercaDisplays.particle(world, WARN, from.x, from.y, from.z);
        }
        if (progress == 0) {
            CoppercaDisplays.playSound(world, at, "minecraft:block.amethyst_block.resonate", 2.5F, 0.5F);
        }
    }

    // A cube appearing: a burst of light and frost.
    static void flash(ServerWorld world, Vec3d at) {
        CoppercaDisplays.particle(world, ParticleTypes.END_ROD, at.x, at.y, at.z, 30, 0.2, 0.2, 0.2, 0.25);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 50, 0.4, 0.4, 0.4, 0.3);
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, STATES[0]), at.x, at.y, at.z, 30, 1, 1, 1, 0.2);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.place", 3F, 0.5F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.illusioner.mirror_move", 2.5F, 0.6F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.amethyst_block.chime", 3F, 0.6F);
    }

    static DamageSource source(ServerWorld world, @Nullable Entity owner) {
        return owner instanceof LivingEntity boss ? world.getDamageSources().mobAttack(boss) : world.getDamageSources().magic();
    }

    // Phase 4: every orbiting cube bursts where it is.
    static void breakAll(ServerWorld world, Ring ring) {
        for (UUID id : ring.cubes) {
            if (world.getEntity(id) != null) {
                Vec3d at = world.getEntity(id).getPos();
                CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, STATES[0]), at.x, at.y, at.z, 60, 1.5, 1.5, 1.5, 0.3);
                CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 3F, 0.6F);
            }
            CoppercaDisplays.discard(world, id);
        }
        ring.cubes.clear();
    }

    static void clear(ServerWorld world, Ring ring) {
        ring.cubes.forEach(id -> CoppercaDisplays.discard(world, id));
        ring.cubes.clear();
    }
}
