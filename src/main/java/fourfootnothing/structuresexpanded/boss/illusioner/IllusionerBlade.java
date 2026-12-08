package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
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

// Phase 2, every 30s: a line of ice blocks (blue ice and packed ice by turns) grows out of the arena's middle to its edge one block at a
// time (a pale ring marks its reach), then spins twice round the arena clockwise (seen from above), 6s a turn. One block high: jump it.
// Anyone it touches (feet to head) takes exactly 3 hearts (through armour), once a turn; no freeze. The phase 2 pillar spins shorter ones round it at its levels until it slams.
// Saved: the arena's lines with the world, the pillar's in its fight (IllusionerPillar); their blocks are made again.
final class IllusionerBlade {

    private static final int FORM = 30, TURN = 120, TURNS = 2, SWEEP = TURN * TURNS, GROW = 3;
    private static final int SMOOTH = 3; // spin interpolated over 3 ticks (1 jittered), drawn SMOOTH - 1 ticks ahead so it lines up with the hit check
    private static final float HEIGHT = 1;
    private static final float DAMAGE = 6;
    private static final BlockState[] STATES = {Blocks.BLUE_ICE.getDefaultState(), Blocks.PACKED_ICE.getDefaultState()};
    private static final DustParticleEffect WARN = CoppercaDisplays.dust(0xBFEFFF, 1.2F);

    static final class Blade {
        static final Codec<Blade> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("owner").forGetter(b -> b.owner),
                Vec3d.CODEC.fieldOf("centre").forGetter(b -> b.centre),
                Codec.DOUBLE.fieldOf("length").forGetter(b -> b.length),
                Codec.DOUBLE.fieldOf("start").forGetter(b -> b.start),
                Codec.INT.fieldOf("period").forGetter(b -> b.period),
                Codec.INT.fieldOf("life").forGetter(b -> b.life),
                SavedList.UUIDS.fieldOf("hit").forGetter(b -> b.hit),
                Codec.DOUBLE.fieldOf("angle").forGetter(b -> b.angle),
                Codec.INT.fieldOf("age").forGetter(b -> b.age),
                Codec.INT.fieldOf("turn").forGetter(b -> b.turn)
        ).apply(instance, (owner, centre, length, start, period, life, hit, angle, age, turn) -> {
            Blade blade = new Blade(owner, centre, length, start, period, life);
            blade.hit.addAll(hit);
            blade.angle = angle;
            blade.age = age;
            blade.turn = turn;
            blade.loaded = true;
            return blade;
        }));

        final UUID owner;
        final Vec3d centre;
        final double length, start;
        final int period, life; // ticks a turn (negative: anticlockwise), age it shatters at (MAX_VALUE: when ended)
        final List<UUID> blocks = new ArrayList<>(); // block i covers i to i + 1 out from the middle
        final Set<UUID> hit = new HashSet<>();
        double angle; // atan2(dz, dx): growing = clockwise from above
        int age, turn;
        boolean loaded; // read from a save: its blocks are made again

        Blade(UUID owner, Vec3d centre, double length, double start, int period, int life) {
            this.period = period;
            this.life = life;
            this.owner = owner;
            this.centre = centre;
            this.length = length;
            this.start = start;
            this.angle = start;
        }
    }

    private static final SavedList<Blade> BLADES = new SavedList<>("illusioner_blades", Blade.CODEC); // the arena's (the pillar's are in its fight)

    static void register() { // loads the saved list's type at startup
    }

    static void start(ServerWorld world, LivingEntity boss, PupilArena arena) {
        Vec3d centre = arena.surface(arena.centre.x, arena.centre.z);
        BLADES.of(world).add(make(world, boss, centre, arena.radius - 1, TURN, FORM + SWEEP));
        CoppercaDisplays.playSound(world, centre, "minecraft:item.trident.riptide_3", 4F, 0.6F);
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.illusioner.prepare_mirror", 4F, 0.7F);
    }

    // A line round 'centre' that spins until end(), stepped by its owner (the pillar's levels).
    static Blade start(ServerWorld world, LivingEntity boss, Vec3d centre, double length, int period) {
        return make(world, boss, centre, length, period, Integer.MAX_VALUE);
    }

    private static Blade make(ServerWorld world, LivingEntity boss, Vec3d centre, double length, int period, int life) {
        double start = world.getRandom().nextDouble() * Math.PI * 2;
        Blade blade = new Blade(boss.getUuid(), centre, length, start, period, life);
        for (int i = 0; i < (int) blade.length; i++) {
            blade.blocks.add(CoppercaDisplays.summonBlock(world, centre, STATES[i % 2], IllusionerBoss.FX_TAG, transform(i, start, 0.01F), 1));
        }
        return blade;
    }

    static void end(ServerWorld world, Blade blade) {
        shatter(world, blade);
    }

    // Read from a save: its blocks as far grown and turned as it was.
    private static void restore(ServerWorld world, Blade blade) {
        blade.loaded = false;
        int count = (int) blade.length;
        double drawn = blade.age <= FORM ? blade.angle : blade.angle + 2 * Math.PI * (SMOOTH - 1) / blade.period;
        for (int i = 0; i < count; i++) {
            float size = blade.age > FORM || i < blade.age * count / FORM ? 1 : 0.01F;
            blade.blocks.add(CoppercaDisplays.summonBlock(world, blade.centre, STATES[i % 2], IllusionerBoss.FX_TAG, transform(i, drawn, size), 1));
        }
    }

    // Block i of the line turned to the angle (atan2 convention), scaled round its own middle (0 = not there yet).
    private static AffineTransformation transform(int i, double angle, float size) {
        Quaternionf turn = new Quaternionf().rotationY((float) -angle);
        float half = (1 - size) / 2;
        Vector3f offset = turn.transform(new Vector3f(i + half, 0, -0.5F + half));
        return new AffineTransformation(offset, turn, new Vector3f(size, size * HEIGHT, size), new Quaternionf());
    }

    static void tick(ServerWorld world) {
        BLADES.of(world).removeIf(blade -> !SavedList.waits(world, blade.owner) && step(world, blade));
    }

    // One tick of a line; true once it has shattered.
    static boolean step(ServerWorld world, Blade blade) {
        if (blade.loaded) {
            restore(world, blade);
        }
        {
            int age = ++blade.age;
            if (age <= FORM) { // grows out to the rim a block at a time; a pale ring marks its reach
                int count = blade.blocks.size();
                for (int i = (age - 1) * count / FORM; i < age * count / FORM; i++) {
                    CoppercaDisplays.animate(world, blade.blocks.get(i), transform(i, blade.angle, 1), GROW);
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
            if (age >= blade.life) {
                shatter(world, blade);
                return true;
            }
            double previous = blade.angle;
            blade.angle = blade.start + 2 * Math.PI * (age - FORM) / blade.period;
            if ((age - FORM) / Math.abs(blade.period) != blade.turn) { // a new turn: it can catch everyone again
                blade.turn = (age - FORM) / Math.abs(blade.period);
                blade.hit.clear();
            }
            double drawn = blade.angle + 2 * Math.PI * (SMOOTH - 1) / blade.period;
            for (int i = 0; i < blade.blocks.size(); i++) {
                CoppercaDisplays.animate(world, blade.blocks.get(i), transform(i, drawn, 1), SMOOTH);
            }
            for (int i = 0; i < 3; i++) { // frost off the top
                double r = 1 + world.getRandom().nextDouble() * (blade.length - 1);
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, blade.centre.x + Math.cos(blade.angle) * r, blade.centre.y + HEIGHT + 0.1, blade.centre.z + Math.sin(blade.angle) * r, 1, 0.05, 0.1, 0.05, 0.02);
            }
            if (age % 10 == 0) {
                CoppercaDisplays.playSound(world, blade.centre.add(Math.cos(blade.angle) * blade.length / 2, 0, Math.sin(blade.angle) * blade.length / 2),
                        "minecraft:block.glass.hit", 3F, 0.5F);
            }
            for (ServerPlayerEntity player : world.getPlayers(player -> CoppercaDisplays.isFighter(player) && !blade.hit.contains(player.getUuid()))) {
                double dx = player.getX() - blade.centre.x, dz = player.getZ() - blade.centre.z, feet = player.getY() - blade.centre.y;
                if (Math.hypot(dx, dz) > blade.length + 0.5 || feet + player.getHeight() <= 0 || feet >= HEIGHT) { // any part of them in its layer (a head from the platform below too)
                    continue;
                }
                double swept = MathHelper.wrapDegrees(Math.toDegrees(blade.angle - previous)), into = MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx) - previous));
                double margin = Math.toDegrees(0.8 / Math.max(1, Math.hypot(dx, dz))); // the block's half width and a bit either side
                if (into >= Math.min(0, swept) - margin && into <= Math.max(0, swept) + margin) {
                    blade.hit.add(player.getUuid());
                    player.damage(world, IllusionerBoss.frost(world, "ice_blade"), DAMAGE);
                    CoppercaDisplays.playSound(world, player.getPos(), "minecraft:entity.player.hurt_freeze", 2F, 0.6F);
                    CoppercaGuards.shake(world, player.getPos(), 6, 0.4F);
                }
            }
            return false;
        }
    }

    private static void shatter(ServerWorld world, Blade blade) {
        for (int i = 0; i < 20; i++) {
            double r = blade.length * i / 20;
            CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, STATES[0]), blade.centre.x + Math.cos(blade.angle) * r,
                    blade.centre.y + 0.5, blade.centre.z + Math.sin(blade.angle) * r, 6, 0.3, 0.3, 0.3, 0.1);
        }
        CoppercaDisplays.playSound(world, blade.centre, "minecraft:block.glass.break", 4F, 0.5F);
        blade.blocks.forEach(id -> CoppercaDisplays.discard(world, id));
    }

    static void clear(ServerWorld world, UUID owner) {
        BLADES.of(world).removeIf(blade -> {
            if (blade.owner.equals(owner)) {
                blade.blocks.forEach(id -> CoppercaDisplays.discard(world, id));
                return true;
            }
            return false;
        });
    }
}
