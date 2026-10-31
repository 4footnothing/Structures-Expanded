package fourfootnothing.structuresexpanded.boss.pupil;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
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
import net.minecraft.util.math.random.Random;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// The Illusioner's Pupil's ice hand: a player who leaves the circle (falls, is knocked or flies off with an elytra) is grabbed by a frozen
// arm erupting out of the circle's rim between ice spikes, its hand flung wide. It scoops them up, the three-jointed clawed fingers and
// thumb snapping shut over their head, lifts them on the stretching arm, clenches, then shatters as they're slammed down in the middle
// of the arena. Moved server-side and teleported each tick like PupilPull (which counts them as pulled), so nothing can hold them; no
// fall damage after, only the slam's. Arm and spikes stay where they rose; only the hand follows the player.
final class PupilIceHand {

    private static final int BURST = 5, SNAP = 3, RISE = 18, HANG = 6, SLAM = 6; // ticks
    private static final int LIFT = BURST + SNAP, HURL = LIFT + RISE + HANG;     // when the lift and the hurl start
    private static final int STEP = 2, FADE = 8;      // arm and finger updates; how long broken pieces take to go
    private static final int LEAD = 2;                // displays reach clients this much after the teleported player, so the hand goes first
    private static final double THROW_HEIGHT = 14, TOWARDS_MIDDLE = 0.4; // apex: above the circle, partway to the middle
    private static final double LAND = 2.5;           // from the middle
    private static final float SLAM_DAMAGE = 6;
    private static final float PALM = 3F, PALM_THICK = 0.7F, PLATE_THICK = 0.3F, WRIST_GEM = 0.8F;
    private static final float CORE = 1.3F, SHELL = 1.75F, SPINE = 0.3F, KNUCKLE = 0.24F, KNUCKLE_LENGTH = 0.8F;
    private static final float[] FINGER_Z = {-1.1F, -0.37F, 0.37F, 1.1F};
    private static final double WIDE = -0.45, CLENCHED = 1.12; // curl shares: flung open, squeezed tight
    private static final double SPREAD = 0.35;                 // open fingers fan out this much further
    private static final int SPINES = 6, SPIKES = 10, LAND_SPIKES = 14;

    // One bone of a finger: its bend from the last bone, open and closed, in radians.
    private record Joint(float length, float thick, double open, double closed) {
        double bend(double curl) {
            return open + (closed - open) * curl;
        }
    }

    private static final Joint[] FINGER = {new Joint(2F, 0.72F, 0.15F, 1.2F), new Joint(1.9F, 0.6F, 0.15F, 1F),
            new Joint(1.5F, 0.46F, 0.1F, 1F), new Joint(1F, 0.22F, 0.05F, 0.9F)};
    private static final Joint[] THUMB = {new Joint(1.6F, 0.76F, 0.2F, 1.2F), new Joint(1.6F, 0.58F, 0.15F, 1.2F), new Joint(1F, 0.24F, 0.05F, 0.9F)};

    private static final BlockState ICE = Blocks.ICE.getDefaultState(), PACKED = Blocks.PACKED_ICE.getDefaultState(), BLUE = Blocks.BLUE_ICE.getDefaultState(),
            GLOW = Blocks.SEA_LANTERN.getDefaultState();
    private static final BlockState[] SPIKE_ICE = {BLUE, PACKED, ICE};
    private static final BlockStateParticleEffect BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, PACKED);

    // A spike or spine: a bone from base to tip, relative to where its display stands.
    private record Spike(UUID id, Vector3f base, Vector3f tip, float thick) {
    }

    // A broken piece flying to its end, then gone.
    private static final class Fading {
        final ServerWorld world;
        final UUID id;
        final AffineTransformation end;
        int hold; // ticks before it goes

        Fading(ServerWorld world, UUID id, AffineTransformation end, int hold) {
            this.world = world;
            this.id = id;
            this.end = end;
            this.hold = hold;
        }

        // False once it's gone.
        boolean step() {
            if (hold-- == 0) {
                CoppercaDisplays.animate(world, id, end, FADE);
            }
            if (hold <= -FADE) {
                CoppercaDisplays.discard(world, id);
                return false;
            }
            return true;
        }
    }

    private static final class Grab {
        final ServerWorld world;
        final UUID pupil;
        final Vec3d from, apex, land, rim;
        final Hand frame;
        final List<UUID> hand = new ArrayList<>(); // same order as poses()
        final List<UUID> arm = new ArrayList<>();  // core, shell, then spines (armPoses())
        final List<Spike> spikes = new ArrayList<>();
        int age;
        double curl = WIDE;
        Vec3d at; // where the hand is

        Grab(ServerWorld world, UUID pupil, Vec3d from, Vec3d apex, Vec3d land, Vec3d rim, Hand frame) {
            this.world = world;
            this.pupil = pupil;
            this.from = from;
            this.apex = apex;
            this.land = land;
            this.rim = rim;
            this.frame = frame;
            this.at = rim;
        }
    }

    // Hand space -> display space (from the player's feet). Hand space: x = along the fingers, away from the arena; y = up out of the
    // palm, which lies under their feet; z = across the fingers.
    private record Hand(Quaternionf rotation) {
        static Hand facing(Vec3d out) { // out = horizontal unit vector from the middle to the player
            float dx = (float) out.x, dz = (float) out.z;
            return new Hand(new Quaternionf().setFromNormalized(new Matrix3f(dx, 0, dz, 0, 1, 0, -dz, 0, dx))); // columns x, y, z
        }

        Vector3f place(Vector3f local) {
            return rotation.transform(new Vector3f(local));
        }

        Vector3f wrist() {
            return place(new Vector3f(-PALM / 2, -PALM_THICK / 2, 0));
        }
    }

    private static final Map<UUID, Grab> GRABS = new HashMap<>();
    private static final List<Fading> FADING = new ArrayList<>();

    static void grab(ServerPlayerEntity player, Entity pupil, PupilArena arena) {
        ServerWorld world = (ServerWorld) player.getWorld();
        Vec3d from = player.getPos();
        Vec3d middle = arena.surface(arena.centre.x, arena.centre.z);
        Vec3d apex = new Vec3d(from.x + (middle.x - from.x) * TOWARDS_MIDDLE, Math.max(arena.floorY + 1 + THROW_HEIGHT, from.y + 4), from.z + (middle.z - from.z) * TOWARDS_MIDDLE);
        Vec3d flat = new Vec3d(from.x - middle.x, 0, from.z - middle.z);
        double distance = flat.length();
        Vec3d out = distance < 0.01 ? new Vec3d(1, 0, 0) : flat.multiply(1 / distance);
        Vec3d rim = middle.add(out.multiply(Math.min(distance, PupilArena.RADIUS))).subtract(0, 0.5, 0);
        Hand frame = Hand.facing(out);
        Grab grab = new Grab(world, pupil.getUuid(), from, apex, arena.towerSpot(from, LAND), rim, frame);
        List<BlockState> parts = partBlocks();
        List<AffineTransformation> poses = poses(frame, WIDE);
        for (int i = 0; i < poses.size(); i++) {
            grab.hand.add(CoppercaDisplays.summonBlock(world, rim, parts.get(i), PupilBoss.FX_TAG, poses.get(i), 1));
        }
        for (int i = 0; i < 2 + SPINES; i++) {
            grab.arm.add(CoppercaDisplays.summonBlock(world, rim, i == 0 ? BLUE : i == 1 ? ICE : PACKED, PupilBoss.FX_TAG, segment(new Vector3f(), new Vector3f(0, 0.01F, 0), 0.01F), 0));
        }
        erupt(world, rim, SPIKES, 1.2, 2.6, grab.spikes);
        GRABS.put(player.getUuid(), grab);
        player.stopGliding();
        CoppercaDisplays.particle(world, BITS, rim.x, rim.y + 0.5, rim.z, 50, 1.4, 0.3, 1.4, 0.25);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, from.x, from.y + 0.5, from.z, 30, 0.8, 0.5, 0.8, 0.05);
        CoppercaDisplays.playSound(world, rim, "minecraft:block.glass.break", 2F, 0.5F);
        CoppercaDisplays.playSound(world, rim, "minecraft:entity.evoker.prepare_attack", 2F, 0.8F);
        CoppercaDisplays.playSound(world, rim, "minecraft:block.amethyst_block.break", 2F, 0.5F);
        CoppercaGuards.shake(world, rim, 6, 0.25F);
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
                shatter(world, grab);
                it.remove();
            }
        }
        FADING.removeIf(fading -> fading.world == world && !fading.step());
    }

    // One tick of a grab; false once they've landed.
    private static boolean step(ServerWorld world, Grab grab, ServerPlayerEntity player) {
        int age = grab.age++;
        Vec3d pos;
        if (age < BURST) { // the arm shoots out of the rim with its hand flung wide, and overshoots a little
            pos = grab.from;
            moveHand(world, grab, grab.rim.lerp(grab.from, easeOutBack((age + 1) / (double) BURST)), 1);
        } else if (age < LIFT) { // it scoops them up and snaps shut
            pos = grab.from;
            if (age == BURST) {
                moveHand(world, grab, pos, STEP);
                curl(world, grab, 1, SNAP);
                CoppercaDisplays.particle(world, BITS, pos.x, pos.y + 1, pos.z, 30, 1.2, 1, 1.2, 0.2);
                CoppercaDisplays.playSound(world, pos, "minecraft:entity.player.hurt_freeze", 2F, 0.6F);
                CoppercaDisplays.playSound(world, pos, "minecraft:block.glass.break", 2F, 0.7F);
                CoppercaGuards.shake(world, pos, 8, 0.5F);
            }
        } else if (age < LIFT + RISE) { // lifted on the stretching arm, frost winding round them
            pos = lifted(grab, age);
            moveHand(world, grab, lifted(grab, age + LEAD), (age - LIFT) % STEP == 0 ? STEP : 0);
            for (int strand = 0; strand < 2; strand++) {
                double angle = age * 0.7 + strand * Math.PI;
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pos.x + Math.cos(angle) * 2.4, pos.y + 0.4 + age % 6 * 0.4, pos.z + Math.sin(angle) * 2.4, 2, 0.05, 0.05, 0.05, 0);
            }
            if (age == LIFT) {
                CoppercaDisplays.playSound(world, pos, "minecraft:entity.illusioner.cast_spell", 2F, 0.7F);
            }
        } else if (age < HURL) { // it squeezes, then lets the cracks spread
            pos = grab.apex;
            if (age == LIFT + RISE) {
                curl(world, grab, CLENCHED, STEP);
                CoppercaDisplays.playSound(world, pos, "minecraft:block.amethyst_block.break", 2F, 0.6F);
            }
            CoppercaDisplays.particle(world, BITS, pos.x, pos.y + 1, pos.z, 6, 1.2, 1, 1.2, 0.05);
        } else if (age == HURL) { // the hand bursts as it hurls them down
            pos = grab.apex;
            shatter(world, grab);
            CoppercaDisplays.particle(world, BITS, pos.x, pos.y + 1, pos.z, 60, 1.5, 1.2, 1.5, 0.3);
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pos.x, pos.y + 1, pos.z, 40, 1.5, 1.2, 1.5, 0.15);
            CoppercaDisplays.playSound(world, pos, "minecraft:block.glass.break", 2F, 0.6F);
            CoppercaDisplays.playSound(world, pos, "minecraft:entity.illusioner.mirror_move", 2F, 0.6F);
            CoppercaGuards.shake(world, pos, 8, 0.5F);
        } else if (age < HURL + SLAM) { // slammed into the middle
            double t = (age - HURL) / (double) SLAM;
            pos = grab.apex.lerp(grab.land, t * t);
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pos.x, pos.y + 1, pos.z, 4, 0.3, 0.5, 0.3, 0.02);
        } else {
            land(world, grab, player);
            return false;
        }
        if (!grab.hand.isEmpty() && age % 2 == 0) { // frost coming off the hand
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pos.x, pos.y + 0.9, pos.z, 4, 1.4, 1.2, 1.4, 0.01);
            CoppercaDisplays.particle(world, ParticleTypes.WHITE_ASH, pos.x, pos.y + 0.9, pos.z, 6, 1.5, 1.4, 1.5, 0);
        }
        player.networkHandler.requestTeleport(new PlayerPosition(pos, Vec3d.ZERO, 0, 0), PositionFlag.ROT); // keeps their view
        player.onLanding(); // no fall damage
        if (player.isGliding()) {
            player.stopGliding();
        }
        return true;
    }

    private static Vec3d lifted(Grab grab, int age) {
        return grab.from.lerp(grab.apex, CoppercaDisplays.easeOut(Math.min(RISE, age - LIFT + 1) / (double) RISE));
    }

    private static double easeOutBack(double t) {
        double back = t - 1;
        return 1 + 2.7 * back * back * back + 1.7 * back * back;
    }

    private static void land(ServerWorld world, Grab grab, ServerPlayerEntity player) {
        Vec3d at = grab.land;
        player.networkHandler.requestTeleport(new PlayerPosition(at, Vec3d.ZERO, 0, 0), PositionFlag.ROT);
        player.onLanding();
        List<Spike> spikes = new ArrayList<>();
        erupt(world, at.subtract(0, 0.5, 0), LAND_SPIKES, 1.5, 3.5, spikes);
        spikes.forEach(spike -> sink(world, spike, 6));
        CoppercaDisplays.particle(world, BITS, at.x, at.y, at.z, 60, 1.6, 0.2, 1.6, 0.25);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 0.3, at.z, 40, 2, 0.2, 2, 0.1);
        CoppercaDisplays.playSound(world, at, "minecraft:item.mace.smash_ground_heavy", 2F, 0.7F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 2F, 0.5F);
        CoppercaGuards.shake(world, at, 10, 0.7F);
        if (world.getEntity(grab.pupil) instanceof LivingEntity pupil) {
            player.damage(world, world.getDamageSources().mobAttack(pupil), SLAM_DAMAGE);
        }
    }

    // A ring of spikes bursts up, leaning outwards.
    private static void erupt(ServerWorld world, Vec3d at, int count, double inner, double outer, List<Spike> spikes) {
        Random random = world.getRandom();
        for (int i = 0; i < count; i++) {
            double angle = i * 2 * Math.PI / count + random.nextDouble() * 0.4, radius = inner + random.nextDouble() * (outer - inner);
            float x = (float) Math.cos(angle), z = (float) Math.sin(angle), height = 1.6F + random.nextFloat() * 2F, lean = 0.5F + random.nextFloat() * 0.8F;
            Vector3f base = new Vector3f(x * (float) radius, -0.5F, z * (float) radius);
            Spike spike = new Spike(null, base, new Vector3f(base.x + x * lean, height, base.z + z * lean), 0.35F + random.nextFloat() * 0.4F);
            UUID id = CoppercaDisplays.summonBlock(world, at, SPIKE_ICE[i % SPIKE_ICE.length], PupilBoss.FX_TAG, segment(base, new Vector3f(base).add(0, 0.01F, 0), 0.01F), 0);
            CoppercaDisplays.animate(world, id, segment(spike.base(), spike.tip(), spike.thick()), 3);
            spikes.add(new Spike(id, spike.base(), spike.tip(), spike.thick()));
        }
    }

    // A spike draws back into the ground.
    private static void sink(ServerWorld world, Spike spike, int hold) {
        FADING.add(new Fading(world, spike.id(), segment(spike.base(), new Vector3f(spike.base()).add(0, 0.01F, 0), 0.01F), hold));
    }

    // duration: how long the arm takes to reach the hand (0 = leave the arm for now).
    private static void moveHand(ServerWorld world, Grab grab, Vec3d pos, int duration) {
        grab.at = pos;
        for (UUID id : grab.hand) {
            CoppercaDisplays.move(world, id, pos);
        }
        if (duration > 0) {
            List<AffineTransformation> arm = armPoses(grab, pos);
            for (int i = 0; i < arm.size(); i++) {
                CoppercaDisplays.animate(world, grab.arm.get(i), arm.get(i), duration);
            }
        }
    }

    // Fingers and thumb bent to a share of fully closed (0 = open, 1 = curled over the player).
    private static void curl(ServerWorld world, Grab grab, double share, int duration) {
        grab.curl = share;
        List<AffineTransformation> poses = poses(grab.frame, share);
        for (int i = 0; i < poses.size(); i++) {
            CoppercaDisplays.animate(world, grab.hand.get(i), poses.get(i), duration);
        }
    }

    // The hand bursts into flying ice and the arm and spikes draw back (it lets go, or the grab is over).
    private static void shatter(ServerWorld world, Grab grab) {
        Random random = world.getRandom();
        List<AffineTransformation> poses = poses(grab.frame, grab.curl);
        for (int i = 0; i < grab.hand.size(); i++) {
            AffineTransformation pose = poses.get(i);
            Vector3f flung = pose.getTranslation().add(random.nextFloat() * 8 - 4, random.nextFloat() * 5 - 3, random.nextFloat() * 8 - 4, new Vector3f());
            Quaternionf spin = new Quaternionf(pose.getLeftRotation()).rotateXYZ(random.nextFloat() * 6, random.nextFloat() * 6, random.nextFloat() * 6);
            FADING.add(new Fading(world, grab.hand.get(i), new AffineTransformation(flung, spin, pose.getScale().mul(0.1F, new Vector3f()), new Quaternionf()), 0));
        }
        grab.hand.clear();
        for (UUID id : grab.arm) {
            FADING.add(new Fading(world, id, segment(new Vector3f(), new Vector3f(0, 0.01F, 0), 0.01F), 3));
        }
        grab.arm.clear();
        grab.spikes.forEach(spike -> sink(world, spike, 3));
        grab.spikes.clear();
    }

    // What each part of the hand is made of, in poses()' order.
    private static List<BlockState> partBlocks() {
        List<BlockState> blocks = new ArrayList<>(List.of(PACKED, BLUE, GLOW));
        for (int finger = 0; finger < FINGER_Z.length; finger++) {
            blocks.addAll(List.of(ICE, BLUE, PACKED, BLUE, ICE, BLUE));
        }
        blocks.addAll(List.of(ICE, PACKED, BLUE));
        return blocks;
    }

    // Palm, the armoured plate under it, the glowing wrist gem, then each finger's bones (with knuckle spikes) and the thumb's. share: how far closed.
    private static List<AffineTransformation> poses(Hand frame, double share) {
        List<AffineTransformation> poses = new ArrayList<>();
        poses.add(box(frame, new Vector3f(-PALM / 2, -PALM_THICK, -PALM / 2), PALM, PALM_THICK, PALM));
        poses.add(box(frame, new Vector3f(-PALM / 2 - 0.1F, -PALM_THICK - PLATE_THICK, -PALM / 2 + 0.2F), PALM + 0.2F, PLATE_THICK, PALM - 0.4F));
        Vector3f gem = frame.wrist();
        poses.add(new AffineTransformation(gem.add(0, 0.4F, 0, new Vector3f()), new Quaternionf(frame.rotation()).rotateXYZ(0.8F, 0.6F, 0.8F),
                new Vector3f(WRIST_GEM), new Quaternionf()));
        double fan = 1 + Math.max(0, 1 - Math.max(0, share)) * SPREAD;
        for (float z : FINGER_Z) {
            chain(poses, frame, new Vector3f(PALM / 2, 0, z), new Vector3f(1, 0, (float) ((fan - 1) * z)).normalize(), FINGER, share, 2);
        }
        chain(poses, frame, new Vector3f(-0.9F, 0, PALM / 2), new Vector3f(0, 0, 1), THUMB, share, 0);
        return poses;
    }

    // Bones from base, starting out along 'along' and bending up over the palm joint by joint. The first 'knuckles' bones get a spike on their back.
    private static void chain(List<AffineTransformation> poses, Hand frame, Vector3f base, Vector3f along, Joint[] joints, double share, int knuckles) {
        Vector3f up = new Vector3f(0, 1, 0), at = new Vector3f(base);
        double angle = 0;
        for (int i = 0; i < joints.length; i++) {
            Joint joint = joints[i];
            angle += joint.bend(share);
            float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
            Vector3f next = new Vector3f(along).mul(cos * joint.length()).add(new Vector3f(up).mul(sin * joint.length())).add(at);
            poses.add(segment(frame.place(at), frame.place(next), joint.thick()));
            if (i < knuckles) {
                Vector3f back = new Vector3f(along).mul(sin).sub(new Vector3f(up).mul(cos)).mul(KNUCKLE_LENGTH).add(next);
                poses.add(segment(frame.place(next), frame.place(back), KNUCKLE));
            }
            at = next;
        }
    }

    // The arm from the rim to the wrist of a hand at 'pos': blue ice core, clear shell, spines jutting out along it.
    private static List<AffineTransformation> armPoses(Grab grab, Vec3d pos) {
        Vector3f wrist = pos.subtract(grab.rim).toVector3f().add(grab.frame.wrist());
        List<AffineTransformation> arm = new ArrayList<>(List.of(segment(new Vector3f(), wrist, CORE), segment(new Vector3f(), wrist, SHELL)));
        Vector3f side = new Vector3f(wrist).cross(0, 1, 0);
        if (side.lengthSquared() < 1e-4) {
            side.set(1, 0, 0);
        }
        side.normalize();
        Vector3f over = new Vector3f(wrist).cross(side).normalize();
        for (int i = 0; i < SPINES; i++) {
            double angle = i * 2.4;
            Vector3f base = new Vector3f(wrist).mul((i + 1) / (SPINES + 1F));
            Vector3f jut = new Vector3f(side).mul((float) Math.cos(angle)).add(new Vector3f(over).mul((float) Math.sin(angle)));
            arm.add(segment(base, new Vector3f(jut).mul(1.9F).add(base).add(new Vector3f(wrist).normalize(0.5F)), SPINE));
        }
        return arm;
    }

    // A square bone from one point to another (display space).
    private static AffineTransformation segment(Vector3f from, Vector3f to, float thick) {
        Vector3f along = new Vector3f(to).sub(from);
        float length = Math.max(0.01F, along.length());
        Quaternionf rotation = new Quaternionf().rotationTo(1, 0, 0, along.x, along.y, along.z);
        Vector3f translation = new Vector3f(from).sub(rotation.transform(new Vector3f(0, thick / 2, thick / 2)));
        return new AffineTransformation(translation, rotation, new Vector3f(length, thick, thick), new Quaternionf());
    }

    // A box with its corner at offset (hand space), turned with the hand.
    private static AffineTransformation box(Hand frame, Vector3f offset, float x, float y, float z) {
        return new AffineTransformation(frame.place(offset), new Quaternionf(frame.rotation()), new Vector3f(x, y, z), new Quaternionf());
    }

    // This Pupil's fight is over: everyone it holds is let go (the death pull / reset takes over).
    static void clear(ServerWorld world, UUID pupil) {
        GRABS.values().removeIf(grab -> {
            if (grab.world == world && grab.pupil.equals(pupil)) {
                shatter(world, grab);
                return true;
            }
            return false;
        });
    }

    static void clearAll() {
        GRABS.clear(); // displays are swept as orphans
        FADING.clear();
    }
}
