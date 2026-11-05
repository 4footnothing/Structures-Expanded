package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.effect.Frozen;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// Phase 2, every 30s: a giant ice blade grows out of the arena's middle to its edge, then slices once round the arena clockwise (seen
// from above) in 6s. Built from pieces: a frozen hilt in the middle, then segments tapering to a point, each a blue ice core with a
// clear ice cutting edge along the top and a pale frost line underneath, jagged ice fins raking back off its top edge like a
// serrated blade, frost streaming off its edge and tip. Knee high: jump it.
// Anyone it catches takes exactly 3 hearts (through armour) and is frozen for 5s (Frozen; not while Heated Up).
final class IllusionerBlade {

    private static final int FORM = 30, SWEEP = 120, SEGMENTS = 10;
    private static final float HEIGHT = 0.9F, LIFT = 0.12F, CORE = 0.24F, EDGE = 0.1F, TIP = 0.25F;
    private static final float DAMAGE = 6;
    private static final int FREEZE_TICKS = 100;
    private static final BlockState CORE_STATE = Blocks.BLUE_ICE.getDefaultState(), EDGE_STATE = Blocks.ICE.getDefaultState(),
            FROST_STATE = Blocks.WHITE_STAINED_GLASS.getDefaultState(), HILT_STATE = Blocks.PACKED_ICE.getDefaultState(),
            FIN_STATE = Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState();
    private static final DustParticleEffect WARN = CoppercaDisplays.dust(0xBFEFFF, 1.2F), GLINT = CoppercaDisplays.dust(0x8FD8FF, 0.9F);

    // One piece of the blade, in blade space (x along the blade from the middle, y up, z across), at full length.
    // lean: turned round the blade's length (radians), for the fins.
    private record Piece(BlockState state, float x, float y, float z, float length, float height, float width, float lean) {
        Piece(BlockState state, float x, float y, float z, float length, float height, float width) {
            this(state, x, y, z, length, height, width, 0);
        }
    }

    private static final List<Piece> PIECES = new ArrayList<>();

    static {
        PIECES.add(new Piece(HILT_STATE, -0.7F, 0, -0.7F, 1.4F, 2.2F, 1.4F)); // hilt
        PIECES.add(new Piece(CORE_STATE, -0.9F, 2.2F, -0.9F, 1.8F, 0.35F, 1.8F)); // its cap
        for (int i = 0; i < SEGMENTS; i++) {
            float t = i / (float) SEGMENTS, height = HEIGHT * (1 - (1 - TIP) * t), from = i; // segments: x = their index
            PIECES.add(new Piece(CORE_STATE, from, LIFT, -CORE / 2, 1, height, CORE));
            PIECES.add(new Piece(EDGE_STATE, from, LIFT + height * 0.55F, -EDGE / 2, 1, height * 0.55F, EDGE)); // the cutting edge
            PIECES.add(new Piece(FROST_STATE, from, LIFT - 0.06F, -CORE / 2 - 0.02F, 1, 0.12F, CORE + 0.04F)); // frost underneath
            if (i % 2 == 1) { // a fin raking back off the top edge (behind the cut, against the sweep)
                PIECES.add(new Piece(FIN_STATE, from + 0.2F, LIFT + height * 0.85F, 0, 0.6F, height * 0.9F, 0.16F, 0.7F));
            }
        }
    }

    private static final class Blade {
        final ServerWorld world;
        final UUID owner;
        final Vec3d centre;
        final double length, start;
        final List<UUID> parts = new ArrayList<>(); // same order as PIECES
        final Set<UUID> hit = new HashSet<>();
        double angle; // atan2(dz, dx): growing = clockwise from above
        int age;

        Blade(ServerWorld world, UUID owner, Vec3d centre, double length, double start) {
            this.world = world;
            this.owner = owner;
            this.centre = centre;
            this.length = length;
            this.start = start;
            this.angle = start;
        }
    }

    private static final List<Blade> BLADES = new ArrayList<>();

    static void start(ServerWorld world, LivingEntity boss, PupilArena arena) {
        Vec3d centre = arena.surface(arena.centre.x, arena.centre.z);
        double start = world.getRandom().nextDouble() * Math.PI * 2;
        Blade blade = new Blade(world, boss.getUuid(), centre, arena.radius - 0.5, start);
        for (Piece piece : PIECES) {
            blade.parts.add(CoppercaDisplays.summonBlock(world, centre, piece.state(), IllusionerBoss.FX_TAG, transform(piece, 0.02, start, blade.length), 1));
        }
        BLADES.add(blade);
        CoppercaDisplays.playSound(world, centre, "minecraft:item.trident.riptide_3", 4F, 0.6F);
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.illusioner.prepare_mirror", 4F, 0.7F);
    }

    // A piece turned to the blade's angle (atan2 convention) and stretched to 'grown' of the full length.
    private static AffineTransformation transform(Piece piece, double grown, double angle, double length) {
        boolean along = piece.state() != HILT_STATE && piece.y() < 2; // the hilt and its cap don't stretch
        float unit = (float) ((length - 0.7) / SEGMENTS * grown);
        float x = along ? 0.7F * (float) grown + piece.x() * unit : piece.x(), len = along ? unit : piece.length();
        Quaternionf turn = new Quaternionf().rotationY((float) -angle);
        Vector3f offset = turn.transform(new Vector3f(x, piece.y(), piece.z()));
        return new AffineTransformation(offset, new Quaternionf(turn).rotateX(piece.lean()), new Vector3f(len, piece.height(), piece.width()), new Quaternionf());
    }

    private static void pose(ServerWorld world, Blade blade, double grown, int duration) {
        for (int i = 0; i < PIECES.size(); i++) {
            CoppercaDisplays.animate(world, blade.parts.get(i), transform(PIECES.get(i), grown, blade.angle, blade.length), duration);
        }
    }

    static void tick(ServerWorld world) {
        BLADES.removeIf(blade -> {
            if (blade.world != world) {
                return false;
            }
            int age = ++blade.age;
            if (age <= FORM) { // grows out to the rim; a pale ring marks its reach
                if (age % 2 == 0) {
                    pose(world, blade, CoppercaDisplays.easeOut(age / (double) FORM), 2);
                }
                if (age % 4 == 0) {
                    for (int i = 0; i < 60; i++) {
                        double a = i * Math.PI / 30;
                        CoppercaDisplays.particle(world, WARN, blade.centre.x + Math.cos(a) * blade.length, blade.centre.y + 0.3, blade.centre.z + Math.sin(a) * blade.length);
                    }
                    CoppercaDisplays.playSound(world, blade.centre, "minecraft:block.glass.place", 3F, 0.4F + age * 0.03F);
                }
                return false;
            }
            if (age >= FORM + SWEEP) {
                shatter(world, blade);
                return true;
            }
            double previous = blade.angle;
            blade.angle = blade.start + 2 * Math.PI * (age - FORM) / SWEEP;
            pose(world, blade, 1, 1);
            for (int i = 0; i < 5; i++) { // frost off the edge, a glinting stream off the tip
                double r = 1 + world.getRandom().nextDouble() * (blade.length - 1);
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, blade.centre.x + Math.cos(blade.angle) * r, blade.centre.y + LIFT + HEIGHT, blade.centre.z + Math.sin(blade.angle) * r, 1, 0.05, 0.1, 0.05, 0.02);
            }
            Vec3d tip = blade.centre.add(Math.cos(blade.angle) * blade.length, LIFT + 0.3, Math.sin(blade.angle) * blade.length);
            CoppercaDisplays.particle(world, GLINT, tip.x, tip.y, tip.z, 4, 0.2, 0.2, 0.2, 0);
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, tip.x, tip.y, tip.z, 3, 0.2, 0.2, 0.2, 0.05);
            if (age % 10 == 0) {
                CoppercaDisplays.playSound(world, tip, "minecraft:entity.player.attack.sweep", 3F, 0.5F);
            }
            for (ServerPlayerEntity player : world.getPlayers(player -> CoppercaDisplays.isFighter(player) && !blade.hit.contains(player.getUuid()))) {
                double dx = player.getX() - blade.centre.x, dz = player.getZ() - blade.centre.z, feet = player.getY() - blade.centre.y;
                if (Math.hypot(dx, dz) > blade.length + 0.5 || feet < -0.5 || feet > LIFT + HEIGHT) {
                    continue;
                }
                double swept = MathHelper.wrapDegrees(Math.toDegrees(blade.angle - previous)), into = MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx) - previous));
                double margin = Math.toDegrees(0.5 / Math.max(1, Math.hypot(dx, dz))); // half a block either side
                if (into >= -margin && into <= swept + margin) {
                    blade.hit.add(player.getUuid());
                    player.damage(world, IllusionerBoss.frost(world, "ice_blade"), DAMAGE);
                    Frozen.freeze(player, FREEZE_TICKS);
                    CoppercaDisplays.playSound(world, player.getPos(), "minecraft:entity.player.hurt_freeze", 2F, 0.6F);
                    CoppercaGuards.shake(world, player.getPos(), 6, 0.4F);
                }
            }
            return false;
        });
    }

    private static void shatter(ServerWorld world, Blade blade) {
        for (int i = 0; i < 20; i++) {
            double r = blade.length * i / 20;
            CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, CORE_STATE), blade.centre.x + Math.cos(blade.angle) * r,
                    blade.centre.y + 0.6, blade.centre.z + Math.sin(blade.angle) * r, 6, 0.3, 0.3, 0.3, 0.1);
        }
        CoppercaDisplays.playSound(world, blade.centre, "minecraft:block.glass.break", 4F, 0.5F);
        blade.parts.forEach(id -> CoppercaDisplays.discard(world, id));
    }

    static void clear(ServerWorld world, UUID owner) {
        BLADES.removeIf(blade -> {
            if (blade.owner.equals(owner)) {
                blade.parts.forEach(id -> CoppercaDisplays.discard(world, id));
                return true;
            }
            return false;
        });
    }

    static void clearAll() {
        BLADES.clear();
    }
}
