package fourfootnothing.structuresexpanded.boss.pupil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// The Illusioner's Pupil's ice hand: a player who leaves the circle (falls, is knocked or flies off with an elytra) is grabbed by a frozen
// arm erupting out of the circle's rim between ice spikes, its hand flung wide. It scoops them up, the three-jointed clawed fingers and
// thumb snapping shut over their head, lifts them on the stretching arm, clenches, then swings over and slams them down on a free spot
// next to the Pupil (PupilArena.towerSpot), bursting on impact. The arm pivots on the rim and the hand always follows it: palm up reaching
// out, palm down in the slam. Moved server-side and teleported each tick like PupilPull (which counts them as pulled), so nothing can hold
// them; no fall damage after, only the slam's. Arm and spikes stay where they rose. Grabs are saved with the world (the hand made again
// as far into the grab as it was; the spikes round the rim aren't).
public final class PupilIceHand {

    private static final int BURST = 5, SNAP = 3, RISE = 18, HANG = 6, SLAM = 7; // ticks
    private static final int LIFT = BURST + SNAP, HURL = LIFT + RISE + HANG;     // when the lift and the slam start
    private static final int STEP = 2, FADE = 8;      // arm and finger updates; how long broken pieces take to go
    private static final int LEAD = 2;                // displays reach clients this much after the teleported player, so the hand goes first
    private static final double THROW_HEIGHT = 14, TOWARDS_MIDDLE = 0.4; // apex: above the circle, partway to the middle
    private static final double LAND = 2.5;           // from the middle
    private static final float SLAM_DAMAGE = 6;
    private static final float HOLD = 0.9F;           // the hand turns around this point of the player, their middle
    private static final float PALM = 3F, PALM_THICK = 0.7F, PLATE_THICK = 0.3F;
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

    private static final BlockState ICE = Blocks.ICE.getDefaultState(), PACKED = Blocks.PACKED_ICE.getDefaultState(), BLUE = Blocks.BLUE_ICE.getDefaultState();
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
        static final Codec<Grab> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("player").forGetter(g -> g.player),
                Uuids.INT_STREAM_CODEC.fieldOf("pupil").forGetter(g -> g.pupil),
                Vec3d.CODEC.fieldOf("from").forGetter(g -> g.from),
                Vec3d.CODEC.fieldOf("apex").forGetter(g -> g.apex),
                Vec3d.CODEC.fieldOf("land").forGetter(g -> g.land),
                Vec3d.CODEC.fieldOf("rim").forGetter(g -> g.rim),
                Vec3d.CODEC.fieldOf("out").forGetter(g -> g.out),
                Codec.FLOAT.fieldOf("scale").forGetter(g -> g.scale),
                Codec.INT.fieldOf("age").forGetter(g -> g.age)
        ).apply(instance, (player, pupil, from, apex, land, rim, out, scale, age) -> {
            Grab g = new Grab(player, pupil, from, apex, land, rim, out, scale);
            g.age = age;
            return g;
        }));

        final UUID player, pupil;
        PupilArena arena; // its fight's (PupilArena.ofOwner)
        final Vec3d from, apex, rim, out;
        final float scale;
        Rig rig; // null: read from a save, made again
        final List<Spike> spikes = new ArrayList<>();
        Vec3d land;
        int age;

        Grab(UUID player, UUID pupil, Vec3d from, Vec3d apex, Vec3d land, Vec3d rim, Vec3d out, float scale) {
            this.player = player;
            this.pupil = pupil;
            this.from = from;
            this.apex = apex;
            this.land = land;
            this.rim = rim;
            this.out = out;
            this.scale = scale;
        }
    }

    // A frozen arm rising from a fixed point (rim) with its clawed hand: the grab's, and the Illusioner's giant arms (IllusionerArms).
    // scale 1 = the Pupil's hand. The hand is placed by the point it holds (a player's feet) and turned along the arm unless told otherwise.
    public static final class Rig {
        // What a rig looks like now, to make it again after a reload (its displays aren't saved): IllusionerArms, its floating hands, its vindicator hand.
        public record State(Vec3d rim, Vec3d out, float scale, boolean smooth, boolean armless, Vec3d along, Vec3d side, double curl, Optional<Vec3d> at) {
            public static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Vec3d.CODEC.fieldOf("rim").forGetter(State::rim),
                    Vec3d.CODEC.fieldOf("out").forGetter(State::out),
                    Codec.FLOAT.fieldOf("scale").forGetter(State::scale),
                    Codec.BOOL.fieldOf("smooth").forGetter(State::smooth),
                    Codec.BOOL.fieldOf("armless").forGetter(State::armless),
                    Vec3d.CODEC.fieldOf("along").forGetter(State::along),
                    Vec3d.CODEC.fieldOf("side").forGetter(State::side),
                    Codec.DOUBLE.fieldOf("curl").forGetter(State::curl),
                    Vec3d.CODEC.optionalFieldOf("at").forGetter(State::at)
            ).apply(instance, State::new));
        }

        final Vec3d rim, out;
        final Vector3f hinge; // the level axis the arm swings around
        final float scale;
        Vec3d at; // where it was last moved to
        final List<UUID> hand = new ArrayList<>(); // same order as poses()
        final List<UUID> arm = new ArrayList<>();  // core, shell, then spines (armPoses())
        Hand frame;
        double curl = WIDE;
        boolean smooth; // hand displays glide over each move's duration too, so the arm stays joined to the wrist

        // out: the level direction the arm first reaches along (palm up).
        public Rig(ServerWorld world, Vec3d rim, Vec3d out, float scale, String tag) {
            this.rim = rim;
            this.out = out;
            this.scale = scale;
            this.hinge = new Vector3f((float) -out.z, 0, (float) out.x);
            this.frame = Hand.along(out.toVector3f(), hinge, scale);
            List<BlockState> parts = partBlocks();
            List<AffineTransformation> poses = poses(frame, WIDE);
            for (int i = 0; i < poses.size(); i++) {
                hand.add(CoppercaDisplays.summonBlock(world, rim, parts.get(i), tag, poses.get(i), 1));
            }
            for (int i = 0; i < 2 + SPINES; i++) {
                arm.add(CoppercaDisplays.summonBlock(world, rim, i == 0 ? BLUE : i == 1 ? ICE : PACKED, tag, segment(new Vector3f(), new Vector3f(0, 0.01F, 0), 0.01F), 0));
            }
        }

        public State state() {
            return new State(rim, out, scale, smooth, arm.isEmpty(), new Vec3d(frame.rotation().transform(new Vector3f(1, 0, 0))),
                    new Vec3d(frame.rotation().transform(new Vector3f(0, 0, 1))), curl, Optional.ofNullable(at));
        }

        // The rig again from a save, posed as it was.
        public static Rig of(ServerWorld world, State state, String tag) {
            Rig rig = new Rig(world, state.rim(), state.out(), state.scale(), tag);
            rig.smooth = state.smooth();
            if (state.armless()) {
                rig.arm.forEach(id -> CoppercaDisplays.discard(world, id));
                rig.arm.clear();
            }
            rig.frame = Hand.along(state.along().toVector3f(), state.side().toVector3f(), state.scale());
            rig.curl(world, state.curl(), 1);
            state.at().ifPresent(at -> rig.move(world, at, 1));
            return rig;
        }

        // The hand turns to keep pointing along the arm from the rim, unless it's too close to tell (or would turn edge on to its hinge).
        public void aim(Vec3d pos) {
            Vector3f along = pos.subtract(rim).toVector3f();
            if (along.lengthSquared() > 1 && Math.abs(new Vector3f(along).normalize().dot(hinge)) < 0.95F) {
                frame = Hand.along(along, hinge, scale);
            }
        }

        // The hand turned so its fingers point this way (not necessarily along the arm); the palm faces round the hinge.
        public void turn(Vec3d fingers) {
            frame = Hand.along(fingers.toVector3f(), hinge, scale);
        }

        // The same with the thumb's side of the hand towards 'thumb' instead (e.g. up: the hand stands on its little finger's edge).
        public void turn(Vec3d fingers, Vec3d thumb) {
            frame = Hand.along(fingers.toVector3f(), thumb.toVector3f(), scale);
        }

        public Rig smooth() {
            smooth = true;
            return this;
        }

        // The arm crumbles back into the rim; the hand stays whole (cracks healed) and glides on its own: the Illusioner's floating hands.
        public Rig detach(ServerWorld world) {
            drawBack(world);
            List<BlockState> parts = partBlocks();
            for (int i = 0; i < hand.size(); i++) {
                if (world.getEntity(hand.get(i)) instanceof DisplayEntity.BlockDisplayEntity display) {
                    display.setBlockState(parts.get(i));
                }
            }
            return smooth();
        }

        // The arm draws back into the rim, wherever its displays stand.
        private void drawBack(ServerWorld world) {
            for (UUID id : arm) {
                Entity display = world.getEntity(id);
                Vector3f back = display == null ? new Vector3f() : rim.subtract(display.getPos()).toVector3f();
                FADING.add(new Fading(world, id, segment(back, new Vector3f(back).add(0, 0.01F, 0), 0.01F), 3));
            }
            arm.clear();
        }

        // duration: how long the arm takes to reach the hand (0 = leave the arm for now). A smooth rig's arm stands where the hand does and
        // moves with it, so its wrist end can't come apart from the hand (only its rim end, inside the rim, can lag).
        public void move(ServerWorld world, Vec3d pos, int duration) {
            at = pos;
            Vec3d origin = frame.origin(pos);
            for (UUID id : hand) {
                glide(world, id, origin, duration);
            }
            if (duration > 0 && !arm.isEmpty()) {
                Vec3d anchor = smooth ? origin : rim;
                List<AffineTransformation> poses = armPoses(this, origin, anchor);
                for (int i = 0; i < poses.size(); i++) {
                    if (smooth) {
                        glide(world, arm.get(i), anchor, duration);
                    }
                    CoppercaDisplays.animate(world, arm.get(i), poses.get(i), duration);
                }
            }
        }

        private void glide(ServerWorld world, UUID id, Vec3d to, int duration) {
            if (smooth && world.getEntity(id) instanceof DisplayEntity display) {
                display.setTeleportDuration(Math.max(1, duration));
            }
            CoppercaDisplays.move(world, id, to);
        }

        // Fingers and thumb bent to a share of fully closed (0 = open, 1 = curled over the player, WIDE = flung open).
        public void curl(ServerWorld world, double share, int duration) {
            curl = share;
            List<AffineTransformation> poses = poses(frame, share);
            for (int i = 0; i < poses.size(); i++) {
                CoppercaDisplays.animate(world, hand.get(i), poses.get(i), duration);
            }
        }

        // The hand bursts into flying ice and the arm draws back into the rim.
        public void shatter(ServerWorld world) {
            Random random = world.getRandom();
            List<AffineTransformation> poses = poses(frame, curl);
            float fling = 4 * scale;
            for (int i = 0; i < hand.size(); i++) {
                AffineTransformation pose = poses.get(i);
                Vector3f flung = pose.getTranslation().add(random.nextFloat() * fling * 2 - fling, random.nextFloat() * 5 * scale - 1, random.nextFloat() * fling * 2 - fling, new Vector3f());
                Quaternionf spin = new Quaternionf(pose.getLeftRotation()).rotateXYZ(random.nextFloat() * 6, random.nextFloat() * 6, random.nextFloat() * 6);
                FADING.add(new Fading(world, hand.get(i), new AffineTransformation(flung, spin, pose.getScale().mul(0.1F, new Vector3f()), new Quaternionf()), 0));
            }
            hand.clear();
            drawBack(world);
        }

        // The held point that puts the middle of the palm's face here (the hand turned as it is now).
        public Vec3d holding(Vec3d palm) {
            Vector3f p = frame.palm();
            return palm.add(p.x * HOLD, p.y * HOLD - HOLD, p.z * HOLD);
        }

        // Every 'every'-th part of the hand turns into this block (cracks spreading).
        public void recolor(ServerWorld world, BlockState state, int every, int offset) {
            for (int i = offset; i < hand.size(); i += every) {
                if (world.getEntity(hand.get(i)) instanceof DisplayEntity.BlockDisplayEntity display) {
                    display.setBlockState(state);
                }
            }
        }

        // Gone at once (a fight ending).
        public void discard(ServerWorld world) {
            hand.forEach(id -> CoppercaDisplays.discard(world, id));
            arm.forEach(id -> CoppercaDisplays.discard(world, id));
            hand.clear();
            arm.clear();
        }
    }

    // Hand space -> display space. Hand space: x = along the arm and fingers; y = out of the palm, which holds the player; z = across the
    // fingers, level, the hinge the arm swings around. y is the palm's world direction. Hand space sizes are multiplied by scale.
    private record Hand(Quaternionf rotation, Vector3f palm, float scale) {
        static Hand along(Vector3f arm, Vector3f hinge, float scale) {
            Vector3f x = new Vector3f(arm).normalize();
            Vector3f z = new Vector3f(hinge).sub(new Vector3f(x).mul(hinge.dot(x))).normalize();
            Vector3f y = new Vector3f(z).cross(x);
            return new Hand(new Quaternionf().setFromNormalized(new Matrix3f(x, y, z)), y, scale);
        }

        Vector3f place(Vector3f local) {
            return rotation.transform(new Vector3f(local).mul(scale));
        }

        Vector3f wrist() {
            return place(new Vector3f(-PALM / 2, -PALM_THICK / 2, 0));
        }

        // Where the hand's displays stand to hold a player with their feet at pos.
        Vec3d origin(Vec3d pos) {
            return pos.add(-palm.x * HOLD, HOLD - palm.y * HOLD, -palm.z * HOLD);
        }
    }

    private static final SavedList<Grab> GRABS = new SavedList<>("pupil_hand_grabs", Grab.CODEC);
    private static final List<Fading> FADING = new ArrayList<>(); // broken pieces going (not saved: displays aren't)

    static void register() { // loads the saved list's type at startup
    }

    static void grab(ServerPlayerEntity player, Entity pupil, PupilArena arena) {
        grab(player, pupil, arena, 1);
    }

    // scale: how big the hand is (the Illusioner's is twice the Pupil's).
    public static void grab(ServerPlayerEntity player, Entity pupil, PupilArena arena, float scale) {
        ServerWorld world = player.getWorld();
        Vec3d from = player.getPos();
        Vec3d middle = arena.surface(arena.centre.x, arena.centre.z);
        Vec3d apex = new Vec3d(from.x + (middle.x - from.x) * TOWARDS_MIDDLE, Math.max(arena.floorY + 1 + THROW_HEIGHT, from.y + 4), from.z + (middle.z - from.z) * TOWARDS_MIDDLE);
        Vec3d flat = new Vec3d(from.x - middle.x, 0, from.z - middle.z);
        double distance = flat.length();
        Vec3d out = distance < 0.01 ? new Vec3d(1, 0, 0) : flat.multiply(1 / distance);
        Vec3d rim = middle.add(out.multiply(Math.min(distance, arena.radius))).subtract(0, 0.5, 0);
        Grab grab = new Grab(player.getUuid(), pupil.getUuid(), from, apex, arena.towerSpot(from, LAND), rim, out, scale);
        grab.arena = arena;
        grab.rig = new Rig(world, rim, out, scale, PupilBoss.FX_TAG);
        grab.rig.aim(from);
        erupt(world, rim, SPIKES, 1.2 * scale, 2.6 * scale, grab.spikes);
        GRABS.of(world).removeIf(other -> other.player.equals(player.getUuid()));
        GRABS.of(world).add(grab);
        player.stopGliding();
        CoppercaDisplays.particle(world, BITS, rim.x, rim.y + 0.5, rim.z, 50, 1.4, 0.3, 1.4, 0.25);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, from.x, from.y + 0.5, from.z, 30, 0.8, 0.5, 0.8, 0.05);
        CoppercaDisplays.playSound(world, rim, "minecraft:block.glass.break", 2F, 0.5F);
        CoppercaDisplays.playSound(world, rim, "minecraft:entity.evoker.prepare_attack", 2F, 0.8F);
        CoppercaDisplays.playSound(world, rim, "minecraft:block.amethyst_block.break", 2F, 0.5F);
        CoppercaGuards.shake(world, rim, 6, 0.25F * scale);
    }

    static boolean isHeld(ServerPlayerEntity player) {
        return GRABS.of(player.getWorld()).stream().anyMatch(grab -> grab.player.equals(player.getUuid()));
    }

    static void tick(ServerWorld world) {
        Iterator<Grab> it = GRABS.of(world).iterator();
        while (it.hasNext()) {
            Grab grab = it.next();
            grab.arena = PupilArena.ofOwner(grab.pupil);
            if (SavedList.waits(world, grab.pupil) || grab.arena == null) {
                continue;
            }
            if (grab.rig == null) {
                restore(world, grab);
            }
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(grab.player);
            if (player == null || !player.isAlive() || player.getWorld() != world || !step(world, grab, player)) {
                shatter(world, grab);
                it.remove();
            }
        }
        FADING.removeIf(fading -> fading.world == world && !fading.step());
    }

    // One tick of a grab; false once they've landed.
    // Read from a save: the arm and hand again, posed as far into the grab as it was.
    private static void restore(ServerWorld world, Grab grab) {
        grab.rig = new Rig(world, grab.rim, grab.out, grab.scale, PupilBoss.FX_TAG);
        int age = Math.max(0, grab.age - 1);
        Vec3d pos = age < BURST ? grab.rim.lerp(grab.from, easeOutBack((age + 1) / (double) BURST)) : path(grab, age >= LIFT ? age + LEAD : age);
        grab.rig.aim(age < BURST ? grab.from : pos);
        grab.rig.curl(world, age >= LIFT + RISE ? CLENCHED : age >= BURST ? 1 : WIDE, 1);
        grab.rig.move(world, pos, 1);
    }

    private static boolean step(ServerWorld world, Grab grab, ServerPlayerEntity player) {
        int age = grab.age++;
        Vec3d pos = path(grab, age);
        if (age < BURST) { // the arm shoots out of the rim with its hand flung wide, and overshoots a little
            grab.rig.move(world, grab.rig.rim.lerp(grab.from, easeOutBack((age + 1) / (double) BURST)), 1);
        } else if (age < LIFT) { // it scoops them up and snaps shut
            if (age == BURST) {
                grab.rig.move(world, pos, STEP);
                grab.rig.curl(world, 1, SNAP);
                CoppercaDisplays.particle(world, BITS, pos.x, pos.y + 1, pos.z, 30, 1.2, 1, 1.2, 0.2);
                CoppercaDisplays.playSound(world, pos, "minecraft:entity.player.hurt_freeze", 2F, 0.6F);
                CoppercaDisplays.playSound(world, pos, "minecraft:block.glass.break", 2F, 0.7F);
                CoppercaGuards.shake(world, pos, 8, 0.5F);
            }
        } else if (age < LIFT + RISE) { // lifted on the stretching arm, frost winding round them
            swing(world, grab, age, STEP);
            for (int strand = 0; strand < 2; strand++) {
                double angle = age * 0.7 + strand * Math.PI;
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pos.x + Math.cos(angle) * 2.4, pos.y + 0.4 + age % 6 * 0.4, pos.z + Math.sin(angle) * 2.4, 2, 0.05, 0.05, 0.05, 0);
            }
            if (age == LIFT) {
                CoppercaDisplays.playSound(world, pos, "minecraft:entity.illusioner.cast_spell", 2F, 0.7F);
            }
        } else if (age < HURL) { // it squeezes, cracks spreading
            if (age == LIFT + RISE) {
                grab.rig.curl(world, CLENCHED, STEP);
                CoppercaDisplays.playSound(world, pos, "minecraft:block.amethyst_block.break", 2F, 0.6F);
            }
            CoppercaDisplays.particle(world, BITS, pos.x, pos.y + 1, pos.z, 6, 1.2, 1, 1.2, 0.05);
        } else if (age < HURL + SLAM) { // the arm swings over, turning the hand palm down
            if (age == HURL) {
                grab.land = grab.arena.towerSpot(grab.from, LAND); // spikes may have risen since the grab
                CoppercaDisplays.playSound(world, pos, "minecraft:entity.illusioner.mirror_move", 2F, 0.6F);
            }
            swing(world, grab, age, 1);
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pos.x, pos.y + 1, pos.z, 6, 0.8, 0.8, 0.8, 0.02);
        } else {
            land(world, grab, player);
            return false;
        }
        if (age % 2 == 0) { // frost coming off the hand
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

    // Where the player is at this age of the grab.
    private static Vec3d path(Grab grab, int age) {
        if (age < LIFT) {
            return grab.from;
        }
        if (age < HURL) {
            return grab.from.lerp(grab.apex, CoppercaDisplays.easeOut(Math.min(RISE, age - LIFT + 1) / (double) RISE));
        }
        double t = Math.min(SLAM, age - HURL + 1) / (double) SLAM;
        return grab.apex.lerp(grab.land, t * t);
    }

    private static double easeOutBack(double t) {
        double back = t - 1;
        return 1 + 2.7 * back * back * back + 1.7 * back * back;
    }

    private static void land(ServerWorld world, Grab grab, ServerPlayerEntity player) {
        Vec3d at = grab.arena.towerSpot(grab.from, LAND); // the same spot, unless a spike rose during the slam
        player.networkHandler.requestTeleport(new PlayerPosition(at, Vec3d.ZERO, 0, 0), PositionFlag.ROT);
        player.onLanding();
        shatter(world, grab);
        List<Spike> spikes = new ArrayList<>();
        erupt(world, at.subtract(0, 0.5, 0), LAND_SPIKES, 1.5, 3.5, spikes);
        spikes.forEach(spike -> sink(world, spike, 6));
        CoppercaDisplays.particle(world, BITS, at.x, at.y, at.z, 80, 2, 0.3, 2, 0.3);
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

    // The hand follows the arm's swing, ahead of the player. The displays are re-posed every 'every' ticks.
    private static void swing(ServerWorld world, Grab grab, int age, int every) {
        Vec3d pos = path(grab, age + LEAD);
        boolean pose = (age - LIFT) % every == 0;
        if (pose) {
            grab.rig.aim(pos);
            grab.rig.curl(world, grab.rig.curl, every);
        }
        grab.rig.move(world, pos, pose ? every : 0);
    }

    // The hand bursts into flying ice and the arm and spikes draw back (it hit the ground, or the grab is over).
    private static void shatter(ServerWorld world, Grab grab) {
        grab.rig.shatter(world);
        grab.spikes.forEach(spike -> sink(world, spike, 3));
        grab.spikes.clear();
    }

    // What each part of the hand is made of, in poses()' order.
    private static List<BlockState> partBlocks() {
        List<BlockState> blocks = new ArrayList<>(List.of(PACKED, BLUE));
        for (int finger = 0; finger < FINGER_Z.length; finger++) {
            blocks.addAll(List.of(ICE, BLUE, PACKED, BLUE, ICE, BLUE));
        }
        blocks.addAll(List.of(ICE, PACKED, BLUE));
        return blocks;
    }

    // Palm, the armoured plate under it, then each finger's bones (with knuckle spikes) and the thumb's. share: how far closed.
    private static List<AffineTransformation> poses(Hand frame, double share) {
        List<AffineTransformation> poses = new ArrayList<>();
        poses.add(box(frame, new Vector3f(-PALM / 2, -PALM_THICK, -PALM / 2), PALM, PALM_THICK, PALM));
        poses.add(box(frame, new Vector3f(-PALM / 2 - 0.1F, -PALM_THICK - PLATE_THICK, -PALM / 2 + 0.2F), PALM + 0.2F, PLATE_THICK, PALM - 0.4F));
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
            poses.add(segment(frame.place(at), frame.place(next), joint.thick() * frame.scale()));
            if (i < knuckles) {
                Vector3f back = new Vector3f(along).mul(sin).sub(new Vector3f(up).mul(cos)).mul(KNUCKLE_LENGTH).add(next);
                poses.add(segment(frame.place(next), frame.place(back), KNUCKLE * frame.scale()));
            }
            at = next;
        }
    }

    // The arm from the rim to the wrist of a hand standing at 'origin', for displays standing at 'anchor': blue ice core, clear shell,
    // spines jutting out along it. Everything is rolled by the rig's fixed hinge, not by the arm's direction (near vertical it flipped).
    private static List<AffineTransformation> armPoses(Rig rig, Vec3d origin, Vec3d anchor) {
        float scale = rig.scale;
        Vector3f root = rig.rim.subtract(anchor).toVector3f();
        Vector3f end = origin.subtract(anchor).toVector3f().add(rig.frame.wrist());
        Vector3f wrist = new Vector3f(end).sub(root); // along the arm
        List<AffineTransformation> arm = new ArrayList<>(List.of(segment(root, end, CORE * scale, rig.hinge), segment(root, end, SHELL * scale, rig.hinge)));
        Vector3f side = across(wrist, rig.hinge);
        Vector3f over = new Vector3f(wrist).cross(side).normalize();
        for (int i = 0; i < SPINES; i++) {
            double angle = i * 2.4;
            Vector3f base = new Vector3f(wrist).mul((i + 1) / (SPINES + 1F)).add(root);
            Vector3f jut = new Vector3f(side).mul((float) Math.cos(angle)).add(new Vector3f(over).mul((float) Math.sin(angle)));
            arm.add(segment(base, new Vector3f(jut).mul(1.9F * scale).add(base).add(new Vector3f(wrist).normalize(0.5F * scale)), SPINE * scale, side));
        }
        return arm;
    }

    // The unit direction square to 'along' that's closest to 'side' (any square direction if they're parallel).
    private static Vector3f across(Vector3f along, Vector3f side) {
        Vector3f x = new Vector3f(along).normalize();
        Vector3f z = new Vector3f(side).sub(new Vector3f(x).mul(side.dot(x)));
        if (z.lengthSquared() < 1e-4) {
            z = new Vector3f(x).cross(Math.abs(x.y) < 0.9F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0));
        }
        return z.normalize();
    }

    // A square bone from one point to another (display space).
    private static AffineTransformation segment(Vector3f from, Vector3f to, float thick) {
        Vector3f along = new Vector3f(to).sub(from);
        float length = Math.max(0.01F, along.length());
        Quaternionf rotation = new Quaternionf().rotationTo(1, 0, 0, along.x, along.y, along.z);
        Vector3f translation = new Vector3f(from).sub(rotation.transform(new Vector3f(0, thick / 2, thick / 2)));
        return new AffineTransformation(translation, rotation, new Vector3f(length, thick, thick), new Quaternionf());
    }

    // The same bone with a steady roll: its side faces turned towards 'side' however the bone points.
    private static AffineTransformation segment(Vector3f from, Vector3f to, float thick, Vector3f side) {
        Vector3f along = new Vector3f(to).sub(from);
        float length = along.length();
        if (length < 0.01F) {
            return segment(from, to, thick);
        }
        Vector3f x = new Vector3f(along).div(length), z = across(along, side), y = new Vector3f(z).cross(x);
        Quaternionf rotation = new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
        Vector3f translation = new Vector3f(from).sub(rotation.transform(new Vector3f(0, thick / 2, thick / 2)));
        return new AffineTransformation(translation, rotation, new Vector3f(length, thick, thick), new Quaternionf());
    }

    // A box with its corner at offset (hand space), turned with the hand.
    private static AffineTransformation box(Hand frame, Vector3f offset, float x, float y, float z) {
        return new AffineTransformation(frame.place(offset), new Quaternionf(frame.rotation()), new Vector3f(x, y, z).mul(frame.scale()), new Quaternionf());
    }

    // This Pupil's fight is over: everyone it holds is let go (the death pull / reset takes over).
    public static void clear(ServerWorld world, UUID pupil) {
        GRABS.of(world).removeIf(grab -> {
            if (grab.pupil.equals(pupil)) {
                if (grab.rig != null) {
                    shatter(world, grab);
                }
                return true;
            }
            return false;
        });
    }

    static void clearAll() {
        FADING.clear(); // displays are swept as orphans
    }
}
