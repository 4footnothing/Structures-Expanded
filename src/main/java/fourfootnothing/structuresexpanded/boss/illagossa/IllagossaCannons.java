package fourfootnothing.structuresexpanded.boss.illagossa;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// The illager airship's cannons: each barrel tip is a blackstone block with open air on one side (the way it points).
// In Illagossa's fight they fire rolling broadsides (boom, smoke, a cannonball flying off; IllagossaBoss sets how often).
// While she lives they shoot TNT at survival players beside the ship: up to RANGE blocks out from the side, inside the barrel's
// swing (not straight below, above, ahead or behind the ship) and in plain view. A hit throws the player away from the ship.
// Her death sets off explosions all over the ship (effects only). A broadside under way is kept in her saved fight (its age); shots and cannonballs are saved projectiles.
public class IllagossaCannons {

    private static final double RANGE = 30;
    private static final double SWING = 0.85, TILT = 0.7; // tan of how far a barrel turns sideways / up and down
    private static final int DEFEND_INTERVAL = 5, PLAYER_COOLDOWN = 30;
    private static final double SHOT_SPEED = 1.4, SHOT_GRAVITY = 0.03;
    private static final double KNOCK_OFF = 1.6; // how hard a cannon hit throws a player outwards
    private static final int SALVO_STAGGER = 3; // ticks between neighbouring cannons in a broadside
    private static final float BALL_SIZE = 0.35F;
    private static final double BALL_SPEED = 1.8, BALL_GRAVITY = 0.03;
    private static final int DEATH_BOOMS = 36, DEATH_TICKS = 100;

    record Cannon(BlockPos tip, Direction facing) {
        Vec3d muzzle() {
            return Vec3d.ofCenter(tip).add(Vec3d.of(facing.getVector()).multiply(0.8));
        }
    }

    private static final class Boom {
        final ServerWorld world;
        final Vec3d at;
        final @Nullable Cannon cannon; // null = one of the death explosions
        int delay;

        Boom(ServerWorld world, Vec3d at, @Nullable Cannon cannon, int delay) {
            this.world = world;
            this.at = at;
            this.cannon = cannon;
            this.delay = delay;
        }
    }

    private static final List<Boom> BOOMS = new ArrayList<>(); // her death's explosions, waiting to go off
    private static final Map<UUID, Long> COOLDOWNS = new HashMap<>(); // player -> world time of the next shot at them

    static void clear() {
        BOOMS.clear();
        COOLDOWNS.clear();
    }

    // Every blackstone block in the ship with air on exactly one side.
    static List<Cannon> find(ServerWorld world, BlockBox box) {
        List<Cannon> cannons = new ArrayList<>();
        for (BlockPos pos : BlockPos.iterate(box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ())) {
            if (!world.getBlockState(pos).isOf(Blocks.BLACKSTONE)) {
                continue;
            }
            Direction open = null;
            int air = 0;
            for (Direction side : Direction.Type.HORIZONTAL) {
                if (world.getBlockState(pos.offset(side)).isAir()) {
                    open = side;
                    air++;
                }
            }
            if (air == 1) {
                cannons.add(new Cannon(pos.toImmutable(), open));
            }
        }
        cannons.sort(Comparator.comparingInt((Cannon cannon) -> cannon.tip().getX() + cannon.tip().getZ())); // a broadside rolls along the ship
        return cannons;
    }

    static void register() { // loads the class at startup: its saved throws' kind must be known before one lands
    }

    private static final BossProjectiles.Kind BALL = BossProjectiles.kind("illagossa_cannonball", (world, owner, player, impact, data) -> {
    }, (world, owner, impact, data) -> {
    });

    // A broadside under way, ticks since it began (-1: none): every cannon fires once, one after another (both sides together). The next age.
    static int tickSalvo(ServerWorld world, List<Cannon> cannons, int age) {
        if (age < 0) {
            return age;
        }
        age++;
        for (int i = 0; i < cannons.size(); i++) {
            if (1 + (i / 2) * SALVO_STAGGER == age) {
                fire(world, cannons.get(i), true);
            }
        }
        return age > 1 + ((cannons.size() - 1) / 2) * SALVO_STAGGER ? -1 : age;
    }

    // Every few ticks while she lives: shoot at a player beside the ship (one shot per player every PLAYER_COOLDOWN ticks).
    static void defend(MobEntity boss, ServerWorld world, IllagossaBoss.Ship ship) {
        if (ship.cannons().isEmpty() || world.getTime() % DEFEND_INTERVAL != 0) {
            return;
        }
        BlockBox reach = ship.box().expand((int) RANGE);
        for (ServerPlayerEntity player : world.getPlayers(player -> CoppercaDisplays.isFighter(player) && reach.contains(player.getBlockPos()))) {
            if (COOLDOWNS.getOrDefault(player.getUuid(), 0L) > world.getTime()) {
                continue;
            }
            List<Cannon> aiming = ship.cannons().stream().filter(cannon -> canHit(world, cannon, player)).toList();
            if (aiming.isEmpty()) {
                continue;
            }
            COOLDOWNS.put(player.getUuid(), world.getTime() + PLAYER_COOLDOWN);
            shoot(boss, world, aiming.get(world.getRandom().nextInt(aiming.size())), player);
        }
    }

    private static boolean canHit(ServerWorld world, Cannon cannon, ServerPlayerEntity player) {
        Vec3d muzzle = cannon.muzzle(), to = player.getBoundingBox().getCenter().subtract(muzzle);
        Vec3d out = Vec3d.of(cannon.facing().getVector()), along = Vec3d.of(cannon.facing().rotateYClockwise().getVector());
        double distance = to.dotProduct(out);
        if (distance < 1 || distance > RANGE || Math.abs(to.dotProduct(along)) > distance * SWING + 1.5 || Math.abs(to.y) > distance * TILT + 1.5) {
            return false;
        }
        return world.raycast(new RaycastContext(muzzle, player.getEyePos(), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player))
                .getType() == HitResult.Type.MISS;
    }

    // A TNT shot that blows the player off the side of the ship.
    private static void shoot(MobEntity boss, ServerWorld world, Cannon cannon, ServerPlayerEntity player) {
        Vec3d from = cannon.muzzle(), to = player.getBoundingBox().getCenter();
        fire(world, cannon, false);
        int ticks = BossProjectiles.flightTicks(from, to, SHOT_SPEED, 4, 40);
        Vec3d push = Vec3d.of(cannon.facing().getVector()).multiply(KNOCK_OFF);
        IllagossaTnt.launch(world, boss, from, BossProjectiles.aim(from, to, ticks, SHOT_GRAVITY), SHOT_GRAVITY, 0.6F, 0.4F, push);
    }

    // Muzzle blast: boom, flash, smoke rolling out of the barrel; ball = a cannonball flies off (broadsides).
    static void fire(ServerWorld world, Cannon cannon, boolean ball) {
        Vec3d at = cannon.muzzle(), out = Vec3d.of(cannon.facing().getVector());
        Random random = world.getRandom();
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0);
        CoppercaDisplays.particle(world, ParticleTypes.FLAME, at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0.08);
        for (int i = 0; i < 8; i++) { // count 0 = velocity mode: smoke blown out of the barrel
            CoppercaDisplays.particle(world, i % 2 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CLOUD, at.x, at.y, at.z, 0,
                    out.x + (random.nextDouble() - 0.5) * 0.4, (random.nextDouble() - 0.3) * 0.3, out.z + (random.nextDouble() - 0.5) * 0.4, 0.35);
        }
        CoppercaDisplays.playSound(world, at, "minecraft:entity.generic.explode", 3F, 0.5F + random.nextFloat() * 0.25F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.firework_rocket.large_blast", 2F, 0.5F);
        if (ball) {
            Vec3d velocity = out.multiply(BALL_SPEED).add(0, 0.1, 0);
            BossProjectiles.launch(world, BALL, null, new NbtCompound(), BossProjectiles.summonBlock(world, at, Blocks.COAL_BLOCK.getDefaultState(), BALL_SIZE),
                    BALL_SIZE, 0, at, velocity, BALL_GRAVITY, false);
        }
    }

    // Illagossa died: her ship goes up in explosions for a few seconds (no blocks break), every cannon firing once on the way.
    static void explodeShip(ServerWorld world, IllagossaBoss.Ship ship) {
        BlockBox box = ship.box();
        Random random = world.getRandom();
        for (int i = 0; i < DEATH_BOOMS; i++) {
            BlockPos pos = null;
            for (int tries = 0; tries < 20 && pos == null; tries++) { // somewhere on the ship itself, not the air around it
                BlockPos at = new BlockPos(random.nextBetween(box.getMinX(), box.getMaxX()), random.nextBetween(box.getMinY(), box.getMaxY()),
                        random.nextBetween(box.getMinZ(), box.getMaxZ()));
                pos = world.getBlockState(at).isAir() ? null : at;
            }
            if (pos != null) {
                BOOMS.add(new Boom(world, Vec3d.ofCenter(pos), null, 1 + random.nextInt(DEATH_TICKS)));
            }
        }
        for (Cannon cannon : ship.cannons()) {
            BOOMS.add(new Boom(world, cannon.muzzle(), cannon, 1 + random.nextInt(DEATH_TICKS)));
        }
    }

    static void tickWorld(ServerWorld world) {
        Iterator<Boom> it = BOOMS.iterator();
        while (it.hasNext()) {
            Boom boom = it.next();
            if (boom.world != world || --boom.delay > 0) {
                continue;
            }
            it.remove();
            if (boom.cannon != null) {
                fire(world, boom.cannon, true); // fire() may launch a cannonball, never adds booms
            } else {
                blast(world, boom.at);
            }
        }
    }

    // One of the death explosions: a big boom with fire and smoke, nobody hurt.
    private static void blast(ServerWorld world, Vec3d at) {
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        CoppercaDisplays.particle(world, ParticleTypes.FLAME, at.x, at.y, at.z, 20, 0.8, 0.8, 0.8, 0.1);
        CoppercaDisplays.particle(world, ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 12, 1, 1, 1, 0.05);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.generic.explode", 4F, 0.6F + world.getRandom().nextFloat() * 0.4F);
    }
}
