package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Phases 3-4: ice cubes join an orbit round the Illusioner one by one (frost gathers where each appears, then it spins up out of it),
// then shoot off one by one at the nearest player (5 damage + Slowness II 2s). Once all are gone, a new set starts 3s later. Saved in its
// fight (cubes made again); thrown ones are saved throws.
final class IllusionerOrbit {

    private static final int COUNT = 8, JOIN = 8, GATHER = 5, GROW = 5, WAIT = 20, FIRE = 10, REGROW = 60;
    private static final double RADIUS = 1.7, SPIN = 0.16, SPEED = 1.3, GRAVITY = 0.01;
    private static final float SIZE = 0.6F, DAMAGE = 5;
    private static final int SLOW_TICKS = 40;
    private static final double KNOCKBACK = 0.5; // share of the hit's knockback kept
    private static final BlockState[] STATES = {Blocks.ICE.getDefaultState(), Blocks.PACKED_ICE.getDefaultState(), Blocks.BLUE_ICE.getDefaultState()};

    static final class Orbit {
        static final Codec<Orbit> CODEC = Codec.INT_STREAM.xmap(stream -> {
            int[] v = stream.toArray();
            Orbit orbit = new Orbit();
            if (v.length == 5) {
                orbit.loaded = v[0];
                orbit.age = v[1];
                orbit.wait = v[2];
                orbit.joined = v[3];
                orbit.fired = v[4];
            }
            return orbit;
        }, orbit -> java.util.stream.IntStream.of(orbit.cubes.size(), orbit.age, orbit.wait, orbit.joined, orbit.fired));

        final List<UUID> cubes = new ArrayList<>(); // in the air round it, oldest first
        int age, wait = 20, joined, fired;
        int loaded; // read from a save: this many cubes are made again
    }

    private static final BossProjectiles.Kind CUBE = BossProjectiles.kind("illusioner_orbit_cube", (world, owner, player, impact, data) -> {
        Vec3d before = player.getVelocity();
        player.damage(world, IllusionerGiantCubes.source(world, owner), DAMAGE);
        player.setVelocity(before.add(player.getVelocity().subtract(before).multiply(KNOCKBACK)));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, SLOW_TICKS, 1));
    }, (world, owner, impact, data) -> CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, STATES[1]), impact.x, impact.y, impact.z, 10, 0.2, 0.2, 0.2, 0.1));

    static void register() { // loads the throw kind at startup
    }

    static Orbit create() {
        return new Orbit();
    }

    // Where slot i of the orbit is now (each cube keeps its slot, so nothing jumps when one joins or flies off).
    private static Vec3d spot(MobEntity boss, Orbit orbit, int i) {
        double angle = orbit.age * SPIN + i * 2 * Math.PI / COUNT;
        return boss.getPos().add(Math.cos(angle) * RADIUS, 1 + (i % 2) * 0.7, Math.sin(angle) * RADIUS);
    }

    static void tick(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Orbit orbit = fight.orbit;
        for (; orbit.loaded > 0; orbit.loaded--) { // read from a save: its cubes again
            orbit.cubes.add(BossProjectiles.summonBlock(world, spot(boss, orbit, orbit.fired + orbit.cubes.size()), STATES[(orbit.fired + orbit.cubes.size()) % STATES.length], SIZE));
        }
        if (orbit.wait > 0) {
            orbit.wait--;
            return;
        }
        orbit.age++;
        if (orbit.joined < COUNT) {
            int phase = orbit.age % JOIN;
            Vec3d next = spot(boss, orbit, orbit.joined);
            if (phase >= JOIN - GATHER) { // frost drawing in where the next one appears
                gather(world, next);
            }
            if (phase == 0) {
                UUID cube = BossProjectiles.summonBlock(world, next, STATES[orbit.joined % STATES.length], 0.05F);
                CoppercaDisplays.animate(world, cube, BossProjectiles.spinTransform(SIZE, (float) Math.PI * 2, true), GROW);
                orbit.cubes.add(cube);
                orbit.joined++;
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, next.x, next.y, next.z, 8, 0.1, 0.1, 0.1, 0.08);
                CoppercaDisplays.playSound(world, next, "minecraft:block.amethyst_block.chime", 1.5F, 0.8F + orbit.joined * 0.1F);
            }
        }
        for (int i = 0; i < orbit.cubes.size(); i++) {
            CoppercaDisplays.move(world, orbit.cubes.get(i), spot(boss, orbit, orbit.fired + i));
        }
        if (orbit.joined == COUNT && orbit.age >= COUNT * JOIN + WAIT && orbit.age % FIRE == 0 && !orbit.cubes.isEmpty()) {
            ServerPlayerEntity target = IllusionerBoss.target(world, boss, fight);
            if (target != null) {
                fire(world, boss, orbit, target);
            }
            if (orbit.cubes.isEmpty()) { // all thrown: a break, then a new set
                orbit.joined = 0;
                orbit.fired = 0;
                orbit.age = 0;
                orbit.wait = REGROW;
            }
        }
    }

    private static void gather(ServerWorld world, Vec3d at) {
        Random random = world.getRandom();
        for (int i = 0; i < 3; i++) {
            Vec3d dir = new Vec3d(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            Vec3d from = at.add(dir.multiply(1.2));
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, from.x, from.y, from.z, 0, -dir.x, -dir.y, -dir.z, 0.12);
        }
    }

    private static void fire(ServerWorld world, MobEntity boss, Orbit orbit, ServerPlayerEntity target) {
        UUID cube = orbit.cubes.removeFirst();
        orbit.fired++;
        Vec3d from = world.getEntity(cube) != null ? world.getEntity(cube).getPos() : boss.getPos().add(0, 1.3, 0);
        Vec3d to = target.getPos().add(0, target.getHeight() * 0.5, 0);
        int ticks = BossProjectiles.flightTicks(from, to, SPEED, 4, 40);
        BossProjectiles.launch(world, CUBE, boss, new NbtCompound(), cube, SIZE, 0.4F, from, BossProjectiles.aim(from, to, ticks, GRAVITY), GRAVITY, false);
        CoppercaDisplays.playSound(world, from, "minecraft:entity.snowball.throw", 1.5F, 0.5F);
        CoppercaDisplays.playSound(world, from, "minecraft:block.glass.hit", 1.5F, 1.4F);
    }

    static void clear(ServerWorld world, Orbit orbit) {
        orbit.cubes.forEach(id -> {
            if (world.getEntity(id) != null) {
                Vec3d at = world.getEntity(id).getPos();
                CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, STATES[0]), at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.1);
            }
            CoppercaDisplays.discard(world, id);
        });
        orbit.cubes.clear();
    }
}
