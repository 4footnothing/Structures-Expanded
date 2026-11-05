package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Phases 3-4: ice cubes circle the Illusioner (like the Pupil's shield), then shoot off one by one at the nearest player
// (5 damage + Slowness II 2s). Once all are gone, a new set forms 3s later.
final class IllusionerOrbit {

    private static final int COUNT = 8, CIRCLE = 60, FIRE = 10, REGROW = 60;
    private static final double RADIUS = 1.7, SPIN = 0.16, SPEED = 1.3, GRAVITY = 0.01;
    private static final float SIZE = 0.6F, DAMAGE = 5;
    private static final int SLOW_TICKS = 40;
    private static final BlockState[] STATES = {Blocks.ICE.getDefaultState(), Blocks.PACKED_ICE.getDefaultState(), Blocks.BLUE_ICE.getDefaultState()};

    static final class Orbit {
        final List<UUID> cubes = new ArrayList<>();
        int age, wait = 20;
    }

    static Orbit create() {
        return new Orbit();
    }

    private static Vec3d spot(MobEntity boss, Orbit orbit, int i, int count) {
        double angle = orbit.age * SPIN + i * 2 * Math.PI / count;
        return boss.getPos().add(Math.cos(angle) * RADIUS, 1 + (i % 2) * 0.7, Math.sin(angle) * RADIUS);
    }

    static void tick(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Orbit orbit = fight.orbit;
        orbit.age++;
        if (orbit.cubes.isEmpty()) {
            if (--orbit.wait <= 0) { // a new set forms round it
                for (int i = 0; i < COUNT; i++) {
                    orbit.cubes.add(BossProjectiles.summonBlock(world, spot(boss, orbit, i, COUNT), STATES[i % STATES.length], SIZE));
                }
                orbit.age = 0;
                CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:block.amethyst_block.resonate", 2F, 0.6F);
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, boss.getX(), boss.getY() + 1.2, boss.getZ(), 30, 1, 0.6, 1, 0.05);
            }
            return;
        }
        for (int i = 0; i < orbit.cubes.size(); i++) {
            CoppercaDisplays.move(world, orbit.cubes.get(i), spot(boss, orbit, i, orbit.cubes.size()));
        }
        if (orbit.age >= CIRCLE && orbit.age % FIRE == 0) {
            ServerPlayerEntity target = IllusionerBoss.target(world, boss, fight);
            if (target != null) {
                fire(world, boss, orbit, target);
            }
            if (orbit.cubes.isEmpty()) {
                orbit.wait = REGROW;
            }
        }
    }

    private static void fire(ServerWorld world, MobEntity boss, Orbit orbit, ServerPlayerEntity target) {
        UUID cube = orbit.cubes.removeFirst();
        Vec3d from = world.getEntity(cube) != null ? world.getEntity(cube).getPos() : boss.getPos().add(0, 1.3, 0);
        Vec3d to = target.getPos().add(0, target.getHeight() * 0.5, 0);
        int ticks = BossProjectiles.flightTicks(from, to, SPEED, 4, 40);
        UUID owner = boss.getUuid();
        BossProjectiles.launch(world, cube, true, SIZE, 0.4F, from, BossProjectiles.aim(from, to, ticks, GRAVITY), GRAVITY,
                (w, player, impact) -> {
                    player.damage(w, IllusionerGiantCubes.source(w, owner), DAMAGE);
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, SLOW_TICKS, 1));
                },
                (w, impact) -> CoppercaDisplays.particle(w, new BlockStateParticleEffect(ParticleTypes.BLOCK, STATES[1]), impact.x, impact.y, impact.z, 10, 0.2, 0.2, 0.2, 0.1));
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
