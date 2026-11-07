package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.block.ArenaIceBlock;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

// Phase 2, every 30s (first 24s in, between the ice line's turns): it dashes to the middle, raises its arms, and a 3x3 pillar of ice rises
// under it, a layer every 2 ticks, 20 high. Up there for 10s it rains icicles down on everyone (one at each player every 5 ticks,
// landing within 2.5 of them), then slams the pillar back into the floor (2 layers a tick): shake, floor pops, everyone near thrown out.
final class IllusionerPillar {

    static final int FIRST = 480, EVERY = 600;
    private static final int RAISE = IllusionerDash.TICKS + 2, RISE_START = RAISE + 14, LAYER_TICKS = 2, HEIGHT = 20,
            RISE_END = RISE_START + HEIGHT * LAYER_TICKS, BARRAGE_END = RISE_END + 200, SLAM_END = BARRAGE_END + HEIGHT / 2, DONE = SLAM_END + 10;
    private static final int VOLLEY = 5, PUSH_RADIUS = 3, THROW_RADIUS = 6;
    private static final double SPREAD = 2.5;
    private static final BlockState PACKED = ArenaIceBlock.of(Blocks.PACKED_ICE.getDefaultState()), BLUE = ArenaIceBlock.of(Blocks.BLUE_ICE.getDefaultState());
    private static final BlockStateParticleEffect BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.PACKED_ICE.getDefaultState());

    static final class Pillar {
        final List<BlockPos> placed = new ArrayList<>(); // only blocks it put in air, taken out again
        int age, layers;
    }

    static void start(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        fight.pillar = new Pillar();
        boss.setAiDisabled(true);
        boss.getNavigation().stop();
        IllusionerDash.start(world, boss, fight, IllusionerDash.middle(fight.arena));
    }

    // Every tick while it runs (IllusionerBoss.attack); the dash to the middle moves it first.
    static void tick(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Pillar pillar = fight.pillar;
        PupilArena arena = fight.arena;
        int age = ++pillar.age;
        Vec3d base = IllusionerDash.middle(arena);
        if (age < RAISE) {
            return; // dashing
        }
        if (age == RAISE) {
            IllusionerBoss.cast(boss, fight, RISE_END - RAISE);
            pushOff(world, fight, base, PUSH_RADIUS, 0.9, 0.35);
            CoppercaDisplays.playSound(world, base, "minecraft:entity.illusioner.prepare_mirror", 4F, 0.6F);
            CoppercaDisplays.playSound(world, base, "minecraft:block.beacon.power_select", 3F, 0.5F);
        }
        if (age == RISE_START) {
            pushOff(world, fight, base, PUSH_RADIUS, 0.9, 0.35); // anyone who walked back on isn't built into it
        }
        if (age < RISE_START) { // frost gathering under it
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, base.x, base.y + 0.2, base.z, 8, 1.4, 0.1, 1.4, 0.02);
        } else if (age <= RISE_END) {
            if ((age - RISE_START) % LAYER_TICKS == 0 && pillar.layers < HEIGHT) {
                layer(world, pillar, arena, pillar.layers++);
                if (pillar.layers % 3 == 0) {
                    CoppercaDisplays.playSound(world, base.add(0, pillar.layers, 0), "minecraft:block.glass.place", 3F, 0.5F + pillar.layers * 0.04F);
                }
            }
            CoppercaDisplays.particle(world, BITS, base.x, base.y, base.z, 6, 1.6, 0.2, 1.6, 0.2);
            if (age % 10 == 0) {
                CoppercaGuards.shake(world, base, 8, 0.25F);
            }
        } else if (age <= BARRAGE_END) {
            if (age % VOLLEY == 0) {
                barrage(world, boss, fight);
            }
        } else if (age <= SLAM_END) {
            for (int i = 0; i < 2 && pillar.layers > 0; i++) {
                unlayer(world, pillar, arena, --pillar.layers);
            }
            if (age == SLAM_END) {
                slam(world, fight, base);
            }
        }
        stand(boss, base.add(0, pillar.layers, 0));
        if (age >= DONE) {
            clear(world, fight);
        }
    }

    // On top of the pillar, facing its target.
    private static void stand(MobEntity boss, Vec3d at) {
        float yaw = boss.getTarget() == null ? boss.getYaw()
                : (float) Math.toDegrees(Math.atan2(boss.getTarget().getZ() - at.z, boss.getTarget().getX() - at.x)) - 90;
        boss.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 30);
        boss.setHeadYaw(yaw);
        boss.setBodyYaw(yaw);
        boss.setVelocity(Vec3d.ZERO);
    }

    // One icicle at every player of the fight, aimed within SPREAD of where they're heading.
    private static void barrage(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Random random = world.getRandom();
        for (ServerPlayerEntity player : IllusionerBoss.fighters(world, fight)) {
            Vec3d lead = player.getMovement().multiply(1, 0, 1).multiply(12);
            Vec3d to = player.getPos().add(lead).add((random.nextDouble() - 0.5) * 2 * SPREAD, 0.6, (random.nextDouble() - 0.5) * 2 * SPREAD);
            IllusionerIcicles.shoot(world, boss, to);
        }
    }

    private static void layer(ServerWorld world, Pillar pillar, PupilArena arena, int layer) {
        BlockPos middle = BlockPos.ofFloored(arena.centre.x, arena.floorY + 1 + layer, arena.centre.z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = middle.add(dx, 0, dz);
                if (PupilArena.isClear(world.getBlockState(pos))) {
                    world.setBlockState(pos, (dx == 0) != (dz == 0) || layer % 5 == 4 ? BLUE : PACKED, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                    pillar.placed.add(pos);
                }
            }
        }
    }

    private static void unlayer(ServerWorld world, Pillar pillar, PupilArena arena, int layer) {
        int y = arena.floorY + 1 + layer;
        pillar.placed.removeIf(pos -> {
            if (pos.getY() != y) {
                return false;
            }
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            return true;
        });
        CoppercaDisplays.particle(world, BITS, arena.centre.x, y + 0.5, arena.centre.z, 10, 1.2, 0.3, 1.2, 0.2);
    }

    private static void slam(ServerWorld world, IllusionerBoss.Fight fight, Vec3d base) {
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, base.x, base.y, base.z, 1, 0, 0, 0, 0);
        CoppercaDisplays.particle(world, BITS, base.x, base.y, base.z, 80, 3, 0.3, 3, 0.4);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, base.x, base.y + 0.5, base.z, 60, 4, 0.3, 4, 0.2);
        CoppercaDisplays.playSound(world, base, "minecraft:item.mace.smash_ground_heavy", 5F, 0.5F);
        CoppercaDisplays.playSound(world, base, "minecraft:entity.generic.explode", 4F, 0.7F);
        CoppercaGuards.shake(world, base, 16, 0.8F);
        RaverphalasRoar.popAround(world, BlockPos.ofFloored(base.x, fight.arena.floorY, base.z), 7);
        pushOff(world, fight, base, THROW_RADIUS, 1.4, 0.5);
    }

    // Players of the fight within radius are thrown outwards (no damage).
    private static void pushOff(ServerWorld world, IllusionerBoss.Fight fight, Vec3d centre, double radius, double strength, double up) {
        for (ServerPlayerEntity player : IllusionerBoss.fighters(world, fight)) {
            Vec3d away = player.getPos().subtract(centre).multiply(1, 0, 1);
            if (away.length() > radius || Math.abs(player.getY() - centre.y) > 3) {
                continue;
            }
            Vec3d direction = away.lengthSquared() < 1e-4 ? new Vec3d(1, 0, 0) : away.normalize();
            player.setVelocity(direction.x * strength, up, direction.z * strength);
            player.velocityModified = true;
        }
    }

    // Takes the pillar out at once and gives it its AI back (end of the attack, a phase change, a reset).
    static void clear(ServerWorld world, IllusionerBoss.Fight fight) {
        Pillar pillar = fight.pillar;
        if (pillar == null) {
            return;
        }
        fight.pillar = null;
        pillar.placed.forEach(pos -> world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE));
        if (world.getEntity(fight.id) instanceof MobEntity boss) {
            boss.setAiDisabled(false);
            if (boss.getY() > fight.arena.floorY + 1.5) {
                Vec3d ground = fight.arena.surface(boss.getX(), boss.getZ());
                boss.refreshPositionAndAngles(ground.x, ground.y, ground.z, boss.getYaw(), 0);
            }
        }
    }
}
