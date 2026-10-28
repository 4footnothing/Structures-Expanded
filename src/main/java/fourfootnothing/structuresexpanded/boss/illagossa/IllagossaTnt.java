package fourfootnothing.structuresexpanded.boss.illagossa;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

// Illagossa's TNT: thrown at her target (phases 1, 2, 4) or raining down around every player in the fight (phases 3, 4; phase 4 also
// right on them). It blows up where it lands without breaking blocks; only players are hurt and thrown back (cannon shots use it too).
public class IllagossaTnt {

    private static final float SIZE = 0.7F;
    private static final double THROW_SPEED = 0.9, THROW_GRAVITY = 0.04, SPREAD = 1.5;
    private static final float DAMAGE = 8; // right in the middle, less further out
    private static final double RADIUS = 3.5, PUSH = 0.9, LIFT = 0.4;
    private static final int RAIN_DROPS = 6, RAIN_RADIUS = 5, RAIN_HEIGHT = 16, RAIN_STAGGER = 20;
    private static final double RAIN_GRAVITY = 0.05;
    private static final int WARNING = 30; // ticks the landing spot is marked before the TNT drops
    private static final DustParticleEffect MARK = CoppercaDisplays.dust(0xD02020, 1.2F);

    // A TNT block about to fall: its landing spot is marked first.
    private static final class Drop {
        final ServerWorld world;
        final MobEntity boss;
        final Vec3d ground;
        int spawnIn, marksLeft;

        Drop(ServerWorld world, MobEntity boss, Vec3d ground, int spawnIn) {
            this.world = world;
            this.boss = boss;
            this.ground = ground;
            this.spawnIn = spawnIn;
            this.marksLeft = spawnIn + fallTicks();
        }
    }

    private static final List<Drop> DROPS = new ArrayList<>();

    static void clear() {
        DROPS.clear();
    }

    static void throwTnt(MobEntity boss, ServerWorld world, ServerPlayerEntity target, int count) {
        Vec3d from = boss.getEyePos();
        boss.swingHand(Hand.MAIN_HAND);
        CoppercaDisplays.playSound(world, from, "minecraft:entity.tnt.primed", 1.2F, 1F);
        CoppercaDisplays.playSound(world, from, "minecraft:entity.witch.throw", 1.2F, 0.7F);
        for (int i = 0; i < count; i++) {
            Vec3d to = target.getBoundingBox().getCenter();
            if (i > 0) { // the second one lands beside them
                to = to.add((world.getRandom().nextDouble() - 0.5) * 2 * SPREAD, 0, (world.getRandom().nextDouble() - 0.5) * 2 * SPREAD);
            }
            int ticks = BossProjectiles.flightTicks(from, to, THROW_SPEED, 10, 40);
            launch(world, boss, from, BossProjectiles.aim(from, to, ticks, THROW_GRAVITY), THROW_GRAVITY);
        }
    }

    // A TNT block flying from 'from'; blows up wherever it stops (a player or a block).
    static void launch(ServerWorld world, MobEntity boss, Vec3d from, Vec3d velocity, double gravity) {
        BossProjectiles.launch(world, BossProjectiles.summonBlock(world, from, Blocks.TNT.getDefaultState(), SIZE), true, SIZE, 0.3F,
                from, velocity, gravity, (w, player, impact) -> {
                }, (w, impact) -> explode(w, impact, boss, null));
    }

    // TNT falls on marked spots around every player in the fight (onPlayer: one lands right where they stand).
    static void rain(MobEntity boss, ServerWorld world, boolean onPlayer) {
        Random random = world.getRandom();
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:entity.evoker.prepare_attack", 2F, 0.6F);
        boss.swingHand(Hand.MAIN_HAND);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, boss.getPos(), StructureBosses.FIGHT_RANGE)) {
            for (int i = onPlayer ? -1 : 0; i < RAIN_DROPS; i++) {
                double angle = random.nextDouble() * Math.PI * 2, distance = i < 0 ? 0 : 1.5 + random.nextDouble() * (RAIN_RADIUS - 1.5);
                Vec3d spot = player.getPos().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
                DROPS.add(new Drop(world, boss, ground(world, spot, player), WARNING + random.nextInt(RAIN_STAGGER)));
            }
        }
    }

    // The top of the floor below this spot (the ship's deck), or the player's feet height over open air.
    private static Vec3d ground(ServerWorld world, Vec3d spot, Entity player) {
        HitResult hit = world.raycast(new RaycastContext(spot.add(0, 2, 0), spot.add(0, -12, 0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getPos() : spot;
    }

    private static int fallTicks() {
        return (int) Math.ceil(Math.sqrt(2 * RAIN_HEIGHT / RAIN_GRAVITY));
    }

    static void tickWorld(ServerWorld world) {
        Iterator<Drop> it = DROPS.iterator();
        while (it.hasNext()) {
            Drop drop = it.next();
            if (drop.world != world) {
                continue;
            }
            if (--drop.marksLeft <= 0) {
                it.remove();
                continue;
            }
            if (drop.marksLeft % CoppercaDisplays.STATIC_FX_INTERVAL == 0) { // red ring where it will land
                for (int i = 0; i < 8; i++) {
                    double angle = i * Math.PI / 4;
                    CoppercaDisplays.particle(world, MARK, drop.ground.x + Math.cos(angle) * 0.8, drop.ground.y + 0.1, drop.ground.z + Math.sin(angle) * 0.8);
                }
            }
            if (--drop.spawnIn == 0) {
                Vec3d top = drop.ground.add(0, RAIN_HEIGHT, 0);
                HitResult roof = world.raycast(new RaycastContext(drop.ground.add(0, 1, 0), top, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, drop.boss));
                if (roof.getType() == HitResult.Type.BLOCK) {
                    top = roof.getPos().add(0, -1, 0); // under the balloon / a roof
                }
                launch(world, drop.boss, top, Vec3d.ZERO, RAIN_GRAVITY);
                CoppercaDisplays.playSound(world, top, "minecraft:entity.tnt.primed", 1F, 1.2F);
            }
        }
    }

    // The blast: big boom, no block damage; players nearby are hurt (explosion damage, so Blast Protection helps) and thrown.
    // push: the direction to throw them (a cannon's aim), null = away from the blast.
    static void explode(ServerWorld world, Vec3d at, MobEntity boss, @Nullable Vec3d push) {
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 4, 1, 0.5, 1, 0);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.generic.explode", 2F, 0.8F + world.getRandom().nextFloat() * 0.3F);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, at, RADIUS + 1)) {
            Vec3d centre = player.getBoundingBox().getCenter();
            double distance = centre.distanceTo(at);
            if (distance > RADIUS) {
                continue;
            }
            player.damage(world, world.getDamageSources().explosion(null, boss), DAMAGE * (float) (1 - 0.6 * distance / RADIUS));
            Vec3d away = push != null ? push : centre.subtract(at).multiply(1, 0, 1);
            Vec3d direction = away.lengthSquared() < 1.0E-4 ? Vec3d.ZERO : away.normalize();
            double strength = push != null ? push.length() : PUSH * (1 - 0.5 * distance / RADIUS);
            player.setVelocity(direction.x * strength, LIFT + (push != null ? 0.15 : 0), direction.z * strength);
            player.velocityModified = true;
        }
    }
}
