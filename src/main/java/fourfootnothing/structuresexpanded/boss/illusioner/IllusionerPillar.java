package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.block.ArenaIceBlock;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.boss.pupil.PupilWaterPillars;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Phase 2, every 30s (first 24s in, between the ice line's turns): it dashes to the middle, raises its arms, and a 3x3 pillar of ice rises
// under it, a layer every 2 ticks, 20 high, each layer with a round ice platform floating beside it: a spiral in round the arena up to the top,
// every platform exactly GAP blocks from the last. Four platforms' levels (2, 7, 12, 17) have an ice line spinning round the pillar
// (IllusionerBlade, turns alternate). It waits up there (no shooting) until a player climbs up and hits it; then it slams pillar and
// platforms back into the floor (2 layers a tick): shake, floor pops, everyone near thrown out. Anyone still up high falls (fall damage).
// Blocks of ice spikes standing in the way become the pillar's (PupilWaterPillars.release), so a spike torn out leaves no holes.
// Saved in its fight, its spinning lines too (their blocks made again).
final class IllusionerPillar {

    static final int FIRST = 480, EVERY = 600;
    private static final int RAISE = IllusionerDash.TICKS + 2, RISE_START = RAISE + 14, LAYER_TICKS = 2, HEIGHT = 20,
            RISE_END = RISE_START + HEIGHT * LAYER_TICKS, SETTLE = 10;
    private static final int PUSH_RADIUS = 3, THROW_RADIUS = 6;
    // Platforms: OUTER from the middle at the bottom to INNER at the top (last one level with the top, a jump from it), GAP blocks of air between two.
    private static final double OUTER = 14, INNER = 5, GAP = 1, SEARCH = 0.05; // SEARCH: blocks along the spiral per try
    private static final int DISC = 4, BLADE_EVERY = 5, BLADE_TURN = 100; // platform radius squared; a blade every 5th level from 2 (4 of them), 5s a turn
    private static final double BLADE_REACH = 2.5; // past the platform's centre
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
    private static final BlockState PACKED = ArenaIceBlock.of(Blocks.PACKED_ICE.getDefaultState()), BLUE = ArenaIceBlock.of(Blocks.BLUE_ICE.getDefaultState());
    private static final BlockStateParticleEffect BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.PACKED_ICE.getDefaultState());

    static final class Pillar {
        static final Codec<Pillar> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.listOf().fieldOf("placed").forGetter(p -> p.placed),
                IllusionerBlade.Blade.CODEC.listOf().fieldOf("blades").forGetter(p -> p.blades),
                Codec.DOUBLE.fieldOf("way").forGetter(p -> p.way),
                Codec.DOUBLE.fieldOf("angle").forGetter(p -> p.angle),
                BlockPos.CODEC.optionalFieldOf("last").forGetter(p -> Optional.ofNullable(p.last)),
                Codec.INT_STREAM.xmap(stream -> stream.toArray(), java.util.Arrays::stream).fieldOf("timers").forGetter(p -> new int[] {p.age, p.layers, p.slamAt, p.doneAt})
        ).apply(instance, (placed, blades, way, angle, last, timers) -> {
            Pillar p = new Pillar(way, angle);
            p.placed.addAll(placed);
            p.blades.addAll(blades);
            p.last = last.orElse(null);
            if (timers.length == 4) {
                p.age = timers[0];
                p.layers = timers[1];
                p.slamAt = timers[2];
                p.doneAt = timers[3];
            }
            return p;
        }));

        final List<BlockPos> placed = new ArrayList<>(); // only blocks it put in air or took over from a spike (pillar and platforms), taken out again
        final List<IllusionerBlade.Blade> blades = new ArrayList<>();
        final double way; // the spiral's direction
        double angle;     // the last platform's direction from the middle
        BlockPos last;    // its middle block
        int age, layers, slamAt = -1, doneAt = -1;

        Pillar(double way, double angle) {
            this.way = way;
            this.angle = angle;
        }
    }

    // Platform i's distance from the middle.
    private static double radius(int i) {
        return OUTER + (INNER - OUTER) * i / (HEIGHT - 1);
    }

    static void start(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        Random random = world.getRandom();
        fight.pillar = new Pillar(random.nextBoolean() ? 1 : -1, random.nextDouble() * Math.PI * 2);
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
        pillar.blades.removeIf(blade -> IllusionerBlade.step(world, blade)); // its spinning lines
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
        if (pillar.slamAt >= 0) {
            for (int i = 0; i < 2 && pillar.layers > 0; i++) {
                unlayer(world, pillar, arena, --pillar.layers);
            }
            if (pillar.layers == 0 && pillar.doneAt < 0) {
                slam(world, fight, base);
                pillar.doneAt = age + SETTLE;
            }
        } else if (age < RISE_START) { // frost gathering under it
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, base.x, base.y + 0.2, base.z, 8, 1.4, 0.1, 1.4, 0.02);
        } else if (age <= RISE_END) {
            if ((age - RISE_START) % LAYER_TICKS == 0 && pillar.layers < HEIGHT) {
                layer(world, boss, pillar, arena, pillar.layers++);
                if (pillar.layers % 3 == 0) {
                    CoppercaDisplays.playSound(world, base.add(0, pillar.layers, 0), "minecraft:block.glass.place", 3F, 0.5F + pillar.layers * 0.04F);
                }
            }
            CoppercaDisplays.particle(world, BITS, base.x, base.y, base.z, 6, 1.6, 0.2, 1.6, 0.2);
            if (age % 10 == 0) {
                CoppercaGuards.shake(world, base, 8, 0.25F);
            }
        }
        stand(boss, base.add(0, pillar.layers, 0));
        if (pillar.doneAt >= 0 && age >= pillar.doneAt) {
            clear(world, fight);
        }
    }

    // A player's hit while it's on top (IllusionerBoss, after damage): the blades shatter and the slam starts.
    static void struck(ServerWorld world, IllusionerBoss.Fight fight) {
        Pillar pillar = fight.pillar;
        if (pillar.slamAt >= 0 || pillar.age <= RISE_END) {
            return;
        }
        pillar.slamAt = pillar.age;
        pillar.blades.forEach(blade -> IllusionerBlade.end(world, blade));
        pillar.blades.clear();
        CoppercaDisplays.playSound(world, IllusionerDash.middle(fight.arena).add(0, pillar.layers, 0), "minecraft:entity.illusioner.cast_spell", 4F, 0.5F);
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

    // Pillar layer 'layer', its platform, and on every fifth level a blade spinning round at the platform's top.
    private static void layer(ServerWorld world, MobEntity boss, Pillar pillar, PupilArena arena, int layer) {
        BlockPos middle = BlockPos.ofFloored(arena.centre.x, arena.floorY + 1 + layer, arena.centre.z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                place(world, pillar, middle.add(dx, 0, dz), (dx == 0) != (dz == 0) || layer % 5 == 4 ? BLUE : PACKED);
            }
        }
        double r = radius(layer);
        BlockPos platform = platform(pillar, arena, r, middle.getY());
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dz * dz <= DISC) {
                    place(world, pillar, platform.add(dx, 0, dz), dx * dx + dz * dz >= 2 ? BLUE : PACKED);
                }
            }
        }
        if (layer % BLADE_EVERY == 2) {
            Vec3d centre = arena.surface(arena.centre.x, arena.centre.z).add(0, layer + 1, 0);
            pillar.blades.add(IllusionerBlade.start(world, boss, centre, r + BLADE_REACH, (layer / BLADE_EVERY % 2 == 0 ? 1 : -1) * BLADE_TURN));
        }
    }

    // The next platform's middle block: on along the spiral from the last one to the first spot that leaves GAP blocks between them.
    private static BlockPos platform(Pillar pillar, PupilArena arena, double r, int y) {
        BlockPos spot = spot(arena, pillar.angle, r, y);
        for (int tries = 0; pillar.last != null && tries < 2000 && gap(pillar.last, spot) < GAP; tries++) {
            pillar.angle += pillar.way * SEARCH / r;
            spot = spot(arena, pillar.angle, r, y);
        }
        for (Direction side : Direction.Type.HORIZONTAL) { // a diagonal step went a little past GAP: a block beside it fits exactly
            if (pillar.last != null && gap(pillar.last, spot) > GAP && gap(pillar.last, spot.offset(side)) == GAP) {
                spot = spot.offset(side);
            }
        }
        pillar.last = spot;
        return spot;
    }

    private static BlockPos spot(PupilArena arena, double angle, double r, int y) {
        return BlockPos.ofFloored(arena.centre.x + Math.cos(angle) * r, y, arena.centre.z + Math.sin(angle) * r);
    }

    // Blocks of air between two platforms' nearest blocks, seen from above (0 = touching, corners too).
    private static double gap(BlockPos a, BlockPos b) {
        double least = Double.MAX_VALUE;
        for (int ax = -2; ax <= 2; ax++) {
            for (int az = -2; az <= 2; az++) {
                for (int bx = -2; bx <= 2; bx++) {
                    for (int bz = -2; bz <= 2; bz++) {
                        if (ax * ax + az * az <= DISC && bx * bx + bz * bz <= DISC) {
                            least = Math.min(least, Math.hypot(Math.max(0, Math.abs(b.getX() + bx - a.getX() - ax) - 1), Math.max(0, Math.abs(b.getZ() + bz - a.getZ() - az) - 1)));
                        }
                    }
                }
            }
        }
        return least;
    }

    // Into air, or over a standing ice spike's block (it becomes the pillar's, so the spike being torn out leaves it).
    private static void place(ServerWorld world, Pillar pillar, BlockPos pos, BlockState state) {
        if (PupilArena.isClear(world.getBlockState(pos)) || PupilWaterPillars.release(world, pos)) {
            world.setBlockState(pos, state, FLAGS);
            pillar.placed.add(pos);
        }
    }

    private static void unlayer(ServerWorld world, Pillar pillar, PupilArena arena, int layer) {
        int y = arena.floorY + 1 + layer;
        pillar.placed.removeIf(pos -> {
            if (pos.getY() != y) {
                return false;
            }
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
            CoppercaDisplays.particle(world, BITS, pos.getX() + 0.5, y + 0.5, pos.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.2);
            return true;
        });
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
        pillar.blades.forEach(blade -> IllusionerBlade.end(world, blade));
        pillar.placed.forEach(pos -> world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS));
        if (world.getEntity(fight.id) instanceof MobEntity boss) {
            boss.setAiDisabled(false);
            if (boss.getY() > fight.arena.floorY + 1.5) {
                Vec3d ground = fight.arena.surface(boss.getX(), boss.getZ());
                boss.refreshPositionAndAngles(ground.x, ground.y, ground.z, boss.getYaw(), 0);
            }
        }
    }
}
