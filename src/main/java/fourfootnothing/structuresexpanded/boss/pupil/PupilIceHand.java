package fourfootnothing.structuresexpanded.boss.pupil;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// The Illusioner's Pupil's ice hand: a player who leaves the circle (falls, is knocked or flies off with an elytra) is grabbed by a
// hand of ice bursting out of the ground beside them (forearm going down into the ground, palm standing upright on their outer side,
// four two-jointed fingers and a thumb wrapping round them, so they stand in the gap), thrown up into the air and slammed down in
// the middle of the arena. Moved server-side and teleported each tick like PupilPull (which counts them as
// pulled), so nothing can hold them; no fall damage after, only the slam's.
final class PupilIceHand {

    private static final int EMERGE = 5, CLOSE = 12, RISE = 18, HANG = 5, SLAM = 6; // ticks (CLOSE counts from the start)
    private static final int CURL_STEP = 2;           // finger curl updates (two-jointed fingers bend along an arc)
    private static final double EMERGE_DEPTH = 2;     // the hand comes up from this far below them
    private static final double THROW_HEIGHT = 14, TOWARDS_MIDDLE = 0.4; // apex: above the circle, partway to the middle
    private static final double LAND = 2.5;           // from the middle
    private static final float SLAM_DAMAGE = 6;
    private static final float PALM_X = 2.0F, PALM_Y = 0.45F, PALM_Z = 1.8F, BONE = 0.42F;
    private static final float[] FINGER_Z = {-0.66F, -0.22F, 0.22F, 0.66F};
    private static final float FINGER_1 = 1.5F, FINGER_2 = 1.1F, THUMB_1 = 1.1F, THUMB_2 = 0.9F, THUMB_Z = -0.3F;
    private static final double OPEN_1 = 0.25, CLOSED_1 = 1.75, OPEN_2 = 0.1, CLOSED_2 = 1.3; // joint angles (radians up from flat)
    private static final float GAP = 0.75F; // the curled fingers' gap is this far out from the palm (the player stands in it)
    private static final BlockState FINGER = Blocks.ICE.getDefaultState(), PALM = Blocks.PACKED_ICE.getDefaultState(), ARM = Blocks.BLUE_ICE.getDefaultState();
    private static final BlockStateParticleEffect BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.PACKED_ICE.getDefaultState());

    private static final class Grab {
        final ServerWorld world;
        final UUID pupil;
        final Vec3d from, apex, land;
        final Hand frame;
        final List<UUID> hand = new ArrayList<>(); // forearm, palm, then finger / thumb bones (two each)
        int age;

        Grab(ServerWorld world, UUID pupil, Vec3d from, Vec3d apex, Vec3d land, Hand frame) {
            this.world = world;
            this.pupil = pupil;
            this.from = from;
            this.apex = apex;
            this.land = land;
            this.frame = frame;
        }
    }

    // Hand space -> display space (from the player's feet). Hand space: x = along the fingers, y = out of the palm (where the
    // fingers curl to), z = across the fingers. Turned so z is up and y points at the player from their outer side.
    private record Hand(Quaternionf rotation, Vector3f anchor) {
        static Hand facing(Vec3d out) { // out = horizontal unit vector from the middle to the player
            float dx = (float) out.x, dz = (float) out.z;
            Quaternionf rotation = new Quaternionf().setFromNormalized(new Matrix3f(dz, 0, -dx, -dx, 0, -dz, 0, 1, 0)); // columns x, y, z
            return new Hand(rotation, new Vector3f(dx * GAP, 0.9F, dz * GAP)); // the gap's middle on their middle
        }

        Vector3f place(Vector3f local) {
            return rotation.transform(new Vector3f(local)).add(anchor);
        }
    }

    private static final Map<UUID, Grab> GRABS = new HashMap<>();

    static void grab(ServerPlayerEntity player, Entity pupil, PupilArena arena) {
        ServerWorld world = (ServerWorld) player.getWorld();
        Vec3d from = player.getPos();
        Vec3d middle = arena.surface(arena.centre.x, arena.centre.z);
        Vec3d apex = new Vec3d(from.x + (middle.x - from.x) * TOWARDS_MIDDLE, Math.max(arena.floorY + 1 + THROW_HEIGHT, from.y + 4), from.z + (middle.z - from.z) * TOWARDS_MIDDLE);
        Vec3d out = new Vec3d(from.x - middle.x, 0, from.z - middle.z);
        Hand frame = Hand.facing(out.lengthSquared() < 1e-4 ? new Vec3d(1, 0, 0) : out.normalize());
        Grab grab = new Grab(world, pupil.getUuid(), from, apex, arena.towerSpot(from, LAND), frame);
        Vec3d start = from.subtract(0, EMERGE_DEPTH, 0);
        float wrist = -PALM_Z / 2; // the forearm runs down from the palm's lower edge into the ground
        grab.hand.add(CoppercaDisplays.summonBlock(world, start, ARM, PupilBoss.FX_TAG, box(frame, new Vector3f(-0.6F, -0.75F, wrist - 2.5F), 1.2F, 1.0F, 2.5F), 1));
        grab.hand.add(CoppercaDisplays.summonBlock(world, start, PALM, PupilBoss.FX_TAG, box(frame, new Vector3f(-PALM_X / 2, -PALM_Y, -PALM_Z / 2), PALM_X, PALM_Y, PALM_Z), 1));
        for (AffineTransformation bone : bones(frame, 0)) {
            grab.hand.add(CoppercaDisplays.summonBlock(world, start, FINGER, PupilBoss.FX_TAG, bone, 1));
        }
        GRABS.put(player.getUuid(), grab);
        player.stopGliding();
        CoppercaDisplays.particle(world, BITS, from.x, from.y + 0.2, from.z, 30, 1, 0.2, 1, 0.15);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, from.x, from.y + 0.5, from.z, 30, 0.8, 0.5, 0.8, 0.05);
        CoppercaDisplays.playSound(world, from, "minecraft:block.glass.break", 2F, 0.5F);
        CoppercaDisplays.playSound(world, from, "minecraft:entity.evoker.prepare_attack", 2F, 0.8F);
    }

    static boolean isHeld(ServerPlayerEntity player) {
        return GRABS.containsKey(player.getUuid());
    }

    static void tick(ServerWorld world) {
        Iterator<Map.Entry<UUID, Grab>> it = GRABS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Grab> entry = it.next();
            Grab grab = entry.getValue();
            if (grab.world != world) {
                continue;
            }
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(entry.getKey());
            if (player == null || !player.isAlive() || player.getWorld() != world || !step(world, grab, player)) {
                dropHand(world, grab);
                it.remove();
            }
        }
    }

    // One tick of a grab; false once they've landed.
    private static boolean step(ServerWorld world, Grab grab, ServerPlayerEntity player) {
        int age = grab.age++;
        Vec3d pos;
        if (age < CLOSE) { // the hand bursts up under them, then its fingers curl over them
            pos = grab.from;
            if (age <= EMERGE) {
                moveHand(world, grab, grab.from.subtract(0, EMERGE_DEPTH * (1 - CoppercaDisplays.easeOut(age / (double) EMERGE)), 0));
            } else if ((age - EMERGE) % CURL_STEP == 0) {
                curl(world, grab, Math.min(1, (age - EMERGE) / (double) (CLOSE - EMERGE - 1)));
            }
        } else if (age < CLOSE + RISE) { // thrown up
            pos = grab.from.lerp(grab.apex, CoppercaDisplays.easeOut((age - CLOSE + 1) / (double) RISE));
            moveHand(world, grab, pos);
            if (age == CLOSE) {
                CoppercaDisplays.playSound(world, pos, "minecraft:entity.illusioner.cast_spell", 2F, 0.7F);
            }
        } else if (age < CLOSE + RISE + HANG) { // it opens and lets go at the top
            pos = grab.apex;
            if (age == CLOSE + RISE) {
                curl(world, grab, 0);
            } else if (age == CLOSE + RISE + CURL_STEP + 1) {
                dropHand(world, grab);
                CoppercaDisplays.playSound(world, pos, "minecraft:block.glass.break", 2F, 0.6F);
            }
        } else if (age < CLOSE + RISE + HANG + SLAM) { // slammed into the middle
            double t = (age - CLOSE - RISE - HANG + 1) / (double) SLAM;
            pos = grab.apex.lerp(grab.land, t * t);
            if (age % 2 == 0) {
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pos.x, pos.y + 1, pos.z, 4, 0.3, 0.5, 0.3, 0.02);
            }
        } else {
            land(world, grab, player);
            return false;
        }
        if (!grab.hand.isEmpty() && age % 2 == 0) { // frost coming off the hand
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pos.x, pos.y + 0.9, pos.z, 4, 0.8, 0.8, 0.8, 0.01);
            CoppercaDisplays.particle(world, ParticleTypes.WHITE_ASH, pos.x, pos.y + 0.9, pos.z, 6, 0.9, 0.9, 0.9, 0);
        }
        player.networkHandler.requestTeleport(new PlayerPosition(pos, Vec3d.ZERO, 0, 0), PositionFlag.ROT); // keeps their view
        player.onLanding(); // no fall damage
        if (player.isGliding()) {
            player.stopGliding();
        }
        return true;
    }

    private static void land(ServerWorld world, Grab grab, ServerPlayerEntity player) {
        Vec3d at = grab.land;
        player.networkHandler.requestTeleport(new PlayerPosition(at, Vec3d.ZERO, 0, 0), PositionFlag.ROT);
        player.onLanding();
        CoppercaDisplays.particle(world, BITS, at.x, at.y, at.z, 40, 1.2, 0.2, 1.2, 0.2);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 0.3, at.z, 30, 1.5, 0.2, 1.5, 0.1);
        CoppercaDisplays.playSound(world, at, "minecraft:item.mace.smash_ground_heavy", 2F, 0.7F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 2F, 0.5F);
        if (world.getEntity(grab.pupil) instanceof LivingEntity pupil) {
            player.damage(world, world.getDamageSources().mobAttack(pupil), SLAM_DAMAGE);
        }
    }

    private static void moveHand(ServerWorld world, Grab grab, Vec3d pos) {
        for (UUID id : grab.hand) {
            CoppercaDisplays.move(world, id, pos);
        }
    }

    // Fingers and thumb bent to a share of fully closed (0 = open flat, 1 = curled over the player).
    private static void curl(ServerWorld world, Grab grab, double share) {
        List<AffineTransformation> bones = bones(grab.frame, share);
        for (int i = 0; i < bones.size(); i++) {
            CoppercaDisplays.animate(world, grab.hand.get(i + 2), bones.get(i), CURL_STEP);
        }
    }

    // The hand bursts into ice bits (it lets go, or the grab is over).
    private static void dropHand(ServerWorld world, Grab grab) {
        for (UUID id : grab.hand) {
            Entity part = world.getEntity(id);
            if (part != null && world.getRandom().nextInt(2) == 0) {
                CoppercaDisplays.particle(world, BITS, part.getX(), part.getY() + 0.5, part.getZ(), 8, 0.6, 0.6, 0.6, 0.1);
            }
            CoppercaDisplays.discard(world, id);
        }
        grab.hand.clear();
    }

    // Two bones per finger along the palm's far edge, curling back over it; the thumb mirrored on the near edge.
    private static List<AffineTransformation> bones(Hand frame, double share) {
        double first = OPEN_1 + (CLOSED_1 - OPEN_1) * share, second = first + OPEN_2 + (CLOSED_2 - OPEN_2) * share;
        List<AffineTransformation> bones = new ArrayList<>();
        for (float z : FINGER_Z) {
            Vector3f base = new Vector3f(PALM_X / 2 - BONE / 2, 0, z);
            bones.add(bone(frame, base, first, FINGER_1));
            bones.add(bone(frame, base.add((float) Math.cos(first) * FINGER_1, (float) Math.sin(first) * FINGER_1, 0, new Vector3f()), second, FINGER_2));
        }
        Vector3f thumb = new Vector3f(-PALM_X / 2 + BONE / 2, 0, THUMB_Z);
        bones.add(bone(frame, thumb, Math.PI - first, THUMB_1));
        bones.add(bone(frame, thumb.add((float) -Math.cos(first) * THUMB_1, (float) Math.sin(first) * THUMB_1, 0, new Vector3f()), Math.PI - second, THUMB_2));
        return bones;
    }

    // A bone from base (hand space) pointing along angle in the hand's x-y plane (0 = out along +x, PI/2 = out of the palm).
    private static AffineTransformation bone(Hand frame, Vector3f base, double angle, float length) {
        Quaternionf rotation = new Quaternionf(frame.rotation()).rotateZ((float) angle);
        Vector3f translation = frame.place(base).sub(rotation.transform(new Vector3f(0, BONE / 2, BONE / 2)));
        return new AffineTransformation(translation, rotation, new Vector3f(length, BONE, BONE), new Quaternionf());
    }

    // A box with its corner at offset (hand space), turned with the hand.
    private static AffineTransformation box(Hand frame, Vector3f offset, float x, float y, float z) {
        return new AffineTransformation(frame.place(offset), new Quaternionf(frame.rotation()), new Vector3f(x, y, z), new Quaternionf());
    }

    // This Pupil's fight is over: everyone it holds is let go (the death pull / reset takes over).
    static void clear(ServerWorld world, UUID pupil) {
        GRABS.values().removeIf(grab -> {
            if (grab.world == world && grab.pupil.equals(pupil)) {
                dropHand(world, grab);
                return true;
            }
            return false;
        });
    }

    static void clearAll() {
        GRABS.clear(); // displays are swept as orphans
    }
}
