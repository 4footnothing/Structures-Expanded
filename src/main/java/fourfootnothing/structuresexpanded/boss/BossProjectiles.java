package fourfootnothing.structuresexpanded.boss;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

// Thrown display "projectiles" for the structure bosses (Golem's dirt and roses, Alexnoseder's axe).
// Flies with gravity, optionally tumbles, hits survival players (callback) or breaks on blocks.
public class BossProjectiles {

    public static final String TAG = "structure_boss_projectile";
    private static final int MAX_AGE = 100;
    private static final double HIT_MARGIN = 0.3;

    // What happens when it hits a player / lands (impact = where it stopped).
    public interface OnHit {
        void hit(ServerWorld world, ServerPlayerEntity player, Vec3d impact);
    }

    public interface OnBreak {
        void breakAt(ServerWorld world, Vec3d impact);
    }

    private static final class Projectile {
        final ServerWorld world;
        final UUID display;
        final boolean block;
        final float size;
        final float spin; // radians per tick (0 = no tumbling)
        boolean axe;      // flies edge first (axeTransform)
        final double gravity;
        final OnHit onHit;
        final OnBreak onBreak;
        Vec3d pos;
        Vec3d velocity;
        float angle;
        int age;

        Projectile(ServerWorld world, UUID display, boolean block, float size, float spin, double gravity, OnHit onHit, OnBreak onBreak, Vec3d pos, Vec3d velocity) {
            this.world = world;
            this.display = display;
            this.block = block;
            this.size = size;
            this.spin = spin;
            this.gravity = gravity;
            this.onHit = onHit;
            this.onBreak = onBreak;
            this.pos = pos;
            this.velocity = velocity;
        }
    }

    private static final List<Projectile> PROJECTILES = new ArrayList<>();
    private static final List<Projectile> LAUNCHED = new ArrayList<>(); // launched from a hit/break callback mid-tick (the Pupil's bursting ice balls)
    private static boolean ticking;

    public static void register() {
        CoppercaDisplays.registerTag(TAG); // leftovers after a restart are swept
    }

    // A centred block display (e.g. a held block before it's thrown).
    public static UUID summonBlock(ServerWorld world, Vec3d centre, BlockState state, float size) {
        return CoppercaDisplays.summonBlock(world, centre, state, TAG, spinTransform(size, 0, true), 1);
    }

    public static UUID summonItem(ServerWorld world, Vec3d centre, ItemStack stack, float size) {
        return CoppercaDisplays.summonItem(world, centre, stack, TAG, spinTransform(size, 0, false), 1);
    }

    // An item display held like a thrown axe: its flat side to the left and right, its edge towards the target.
    public static UUID summonAxe(ServerWorld world, Vec3d centre, ItemStack stack, float size) {
        return CoppercaDisplays.summonItem(world, centre, stack, TAG, axeTransform(size, 0), 1);
    }

    // Launches a display from summonAxe: it spins forwards in the plane of its flight, blade leading.
    public static void launchAxe(ServerWorld world, UUID display, float size, float spin, Vec3d pos, Vec3d velocity, double gravity, OnHit onHit, OnBreak onBreak) {
        launch(world, display, false, size, spin, pos, velocity, gravity, onHit, onBreak, true);
    }

    // Launches a display from summonBlock/summonItem.
    public static void launch(ServerWorld world, UUID display, boolean block, float size, float spin, Vec3d pos, Vec3d velocity, double gravity, OnHit onHit, OnBreak onBreak) {
        launch(world, display, block, size, spin, pos, velocity, gravity, onHit, onBreak, false);
    }

    private static void launch(ServerWorld world, UUID display, boolean block, float size, float spin, Vec3d pos, Vec3d velocity, double gravity, OnHit onHit, OnBreak onBreak, boolean axe) {
        if (world.getEntity(display) instanceof DisplayEntity entity) {
            entity.setYaw((float) (MathHelper.atan2(-velocity.x, velocity.z) * MathHelper.DEGREES_PER_RADIAN)); // tumble along the flight path
        }
        Projectile projectile = new Projectile(world, display, block, size, spin, gravity, onHit, onBreak, pos, velocity);
        projectile.axe = axe;
        (ticking ? LAUNCHED : PROJECTILES).add(projectile);
    }

    // Velocity that reaches 'to' in 'ticks' ticks with this gravity (velocity is updated before each move).
    public static Vec3d aim(Vec3d from, Vec3d to, int ticks, double gravity) {
        Vec3d delta = to.subtract(from);
        return new Vec3d(delta.x / ticks, delta.y / ticks + gravity * (ticks + 1) / 2.0, delta.z / ticks);
    }

    // Flight time for a throw of about this speed (blocks per tick), clamped.
    public static int flightTicks(Vec3d from, Vec3d to, double speed, int min, int max) {
        return MathHelper.clamp((int) Math.round(from.distanceTo(to) / speed), min, max);
    }

    public static void tick(ServerWorld world) {
        ticking = true;
        try {
            tickProjectiles(world);
        } finally {
            ticking = false;
            PROJECTILES.addAll(LAUNCHED); // they fly from next tick
            LAUNCHED.clear();
        }
    }

    private static void tickProjectiles(ServerWorld world) {
        Iterator<Projectile> it = PROJECTILES.iterator();
        while (it.hasNext()) {
            Projectile p = it.next();
            if (p.world != world) {
                continue;
            }
            Entity display = world.getEntity(p.display);
            if (display == null || ++p.age > MAX_AGE) {
                CoppercaDisplays.discard(world, p.display);
                it.remove();
                continue;
            }
            p.velocity = p.velocity.add(0, -p.gravity, 0);
            Vec3d next = p.pos.add(p.velocity);
            Vec3d from = p.pos;
            ServerPlayerEntity hitPlayer = world.getEntitiesByClass(ServerPlayerEntity.class, new Box(from, next).expand(1),
                            player -> CoppercaDisplays.isFighter(player) && hits(player.getBoundingBox().expand(HIT_MARGIN), from, next))
                    .stream().findFirst().orElse(null);
            Vec3d impact = null;
            if (hitPlayer != null) {
                impact = hitPlayer.getBoundingBox().getCenter();
                p.onHit.hit(world, hitPlayer, impact);
            } else if (p.age > 2) { // don't break on the thrower's own feet
                HitResult blockHit = world.raycast(new RaycastContext(from, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, display));
                if (blockHit.getType() == HitResult.Type.BLOCK) {
                    impact = blockHit.getPos();
                }
            }
            if (impact != null) {
                p.onBreak.breakAt(world, impact);
                CoppercaDisplays.discard(world, p.display);
                it.remove();
                continue;
            }
            p.pos = next;
            display.setPosition(next.x, next.y, next.z);
            if (p.spin != 0 && p.age % 2 == 0) {
                p.angle += p.spin * 2;
                CoppercaDisplays.animate(world, p.display, p.axe ? axeTransform(p.size, p.angle) : spinTransform(p.size, p.angle, p.block), 2);
            }
        }
    }

    private static boolean hits(Box box, Vec3d from, Vec3d to) {
        return box.contains(from) || box.raycast(from, to).isPresent();
    }

    // Scale + end-over-end rotation around the display's centre (block models start at a corner, item models are centred).
    public static AffineTransformation spinTransform(float size, float angle, boolean block) {
        Quaternionf rotation = new Quaternionf().rotateX(angle);
        Vector3f offset = block ? rotation.transform(new Vector3f(size / 2)).negate() : new Vector3f();
        return new AffineTransformation(offset, rotation, new Vector3f(size), new Quaternionf());
    }

    // An axe item turned edge-on to its flight (item displays are drawn turned half round: -90 degrees puts the blade in front), spun end over end.
    private static AffineTransformation axeTransform(float size, float angle) {
        return new AffineTransformation(new Vector3f(), new Quaternionf().rotateX(angle).rotateY(-MathHelper.HALF_PI), new Vector3f(size), new Quaternionf());
    }

    // Server stopping: nothing kept for the next world (entries hold the old world, which would stay in memory).
    public static void clearAll() {
        PROJECTILES.clear();
        LAUNCHED.clear();
    }
}
