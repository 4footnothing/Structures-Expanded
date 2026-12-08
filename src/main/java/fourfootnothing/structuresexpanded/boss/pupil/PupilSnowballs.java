package fourfootnothing.structuresexpanded.boss.pupil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// Phases 2-3 of the Illusioner's Pupil (every 8s, 4s in phase 3): like Copperca's first trial, lines of snow mark paths across the
// ice circle for 1.5s (6 lines, 8 in phase 3), then a snowball bursts out of the circle's edge at the end of each (alternating
// ends) and shoots along it, spinning, trailing frost: 6 damage to anyone it passes (once per snowball). It bursts at the far edge.
// Lines and snowballs are saved with the world (snowballs made again where they were).
public final class PupilSnowballs {

    private static final int WARN = 30;
    private static final int LINES = 6, LINES_FAST = 8;
    private static final double SPEED = 1.1, HEIGHT = 1.0, HIT_RADIUS = 0.8, ROTATION = Math.toRadians(25);
    private static final float DAMAGE = 6, SIZE = 1.3F, SPIN = 0.6F; // spin: radians per tick
    private static final DustParticleEffect MARK = CoppercaDisplays.dust(0xDDF2FF, 1.0F), TRAIL = CoppercaDisplays.dust(0xF4FBFF, 1.3F);

    private static final class Volley {
        static final Codec<Volley> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("pupil").forGetter(v -> v.pupil),
                Vec3d.CODEC.listOf().fieldOf("ends").forGetter(v -> v.lines.stream().flatMap(line -> java.util.stream.Stream.of(line)).toList()),
                Codec.INT.fieldOf("age").forGetter(v -> v.age)
        ).apply(instance, (pupil, ends, age) -> {
            Volley v = new Volley(pupil);
            for (int i = 0; i + 1 < ends.size(); i += 2) {
                v.lines.add(new Vec3d[] {ends.get(i), ends.get(i + 1)});
            }
            v.age = age;
            return v;
        }));

        final UUID pupil;
        final List<Vec3d[]> lines = new ArrayList<>(); // on the ice, edge to edge
        int age;

        Volley(UUID pupil) {
            this.pupil = pupil;
        }
    }

    private static final class Ball {
        static final Codec<Ball> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("pupil").forGetter(b -> b.pupil),
                Vec3d.CODEC.fieldOf("pos").forGetter(b -> b.pos),
                Vec3d.CODEC.fieldOf("dir").forGetter(b -> b.dir),
                Codec.DOUBLE.fieldOf("length").forGetter(b -> b.length),
                Codec.DOUBLE.fieldOf("travelled").forGetter(b -> b.travelled),
                Uuids.INT_STREAM_CODEC.listOf().xmap(list -> (Set<UUID>) new HashSet<>(list), List::copyOf).fieldOf("hit").forGetter(b -> b.hit)
        ).apply(instance, (pupil, pos, dir, length, travelled, hit) -> {
            Ball b = new Ball(pupil, null, pos, dir, length);
            b.travelled = travelled;
            b.hit.addAll(hit);
            return b;
        }));

        final UUID pupil;
        UUID display; // null: read from a save, made again
        final Vec3d dir;
        final double length;
        final Set<UUID> hit = new HashSet<>();
        Vec3d pos;
        double travelled;

        Ball(UUID pupil, UUID display, Vec3d from, Vec3d to) {
            this(pupil, display, from, to.subtract(from).normalize(), from.distanceTo(to));
        }

        private Ball(UUID pupil, UUID display, Vec3d pos, Vec3d dir, double length) {
            this.pupil = pupil;
            this.display = display;
            this.pos = pos;
            this.dir = dir;
            this.length = length;
        }
    }

    private static final SavedList<Volley> VOLLEYS = new SavedList<>("pupil_snowball_lines", Volley.CODEC);
    private static final SavedList<Ball> BALLS = new SavedList<>("pupil_snowballs", Ball.CODEC);

    static void register() { // loads the saved lists' types at startup
    }

    public static void start(ServerWorld world, MobEntity pupil, PupilArena arena, boolean fast) {
        Volley volley = new Volley(pupil.getUuid());
        int count = fast ? LINES_FAST : LINES;
        double rotation = world.getRandom().nextDouble() * ROTATION + world.getTime() * 0.37; // a different spread each time
        double reach = arena.radius - 1;
        for (int i = 0; i < count; i++) {
            double angle = rotation + i * Math.PI / count;
            Vec3d offset = new Vec3d(Math.cos(angle) * reach, 0, Math.sin(angle) * reach);
            Vec3d middle = arena.surface(arena.centre.x, arena.centre.z);
            volley.lines.add(new Vec3d[] {middle.add(offset), middle.subtract(offset)});
        }
        VOLLEYS.of(world).add(volley);
        CoppercaDisplays.playSound(world, arena.centre, "minecraft:block.powder_snow.place", 2F, 0.6F);
        CoppercaDisplays.playSound(world, arena.centre, "minecraft:entity.evoker.prepare_attack", 1.5F, 1.2F);
    }

    static void tick(ServerWorld world) {
        Iterator<Volley> volleys = VOLLEYS.of(world).iterator();
        while (volleys.hasNext()) {
            Volley volley = volleys.next();
            if (SavedList.waits(world, volley.pupil)) {
                continue;
            }
            if (++volley.age < WARN) {
                if (volley.age % CoppercaDisplays.STATIC_FX_INTERVAL == 0) {
                    for (Vec3d[] line : volley.lines) {
                        CoppercaDisplays.line(world, MARK, line[0].add(0, 0.15, 0), line[1].add(0, 0.15, 0), 0.5);
                    }
                }
                continue;
            }
            for (int i = 0; i < volley.lines.size(); i++) { // alternate ends so they come from both sides
                Vec3d from = volley.lines.get(i)[i % 2].add(0, HEIGHT, 0), to = volley.lines.get(i)[1 - i % 2].add(0, HEIGHT, 0);
                BALLS.of(world).add(new Ball(volley.pupil, snowball(world, from), from, to));
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, from.x, from.y - 0.5, from.z, 12, 0.3, 0.4, 0.3, 0.12);
                CoppercaDisplays.particle(world, ParticleTypes.ITEM_SNOWBALL, from.x, from.y - 0.8, from.z, 8, 0.3, 0.1, 0.3, 0.1);
            }
            Vec3d any = volley.lines.getFirst()[0];
            CoppercaDisplays.playSound(world, any, "minecraft:entity.snow_golem.shoot", 2F, 0.6F);
            CoppercaDisplays.playSound(world, any, "minecraft:block.powder_snow.break", 2F, 0.8F);
            volleys.remove();
        }
        Iterator<Ball> balls = BALLS.of(world).iterator();
        while (balls.hasNext()) {
            Ball ball = balls.next();
            if (SavedList.waits(world, ball.pupil)) {
                continue;
            }
            if (ball.display == null) {
                ball.display = snowball(world, ball.pos);
            }
            Vec3d next = ball.pos.add(ball.dir.multiply(Math.min(SPEED, ball.length - ball.travelled)));
            hitPlayers(world, ball, next);
            CoppercaDisplays.line(world, TRAIL, ball.pos, next, 0.35); // frost streak behind it
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, ball.pos.x, ball.pos.y, ball.pos.z, 2, 0.15, 0.15, 0.15, 0.02);
            ball.pos = next;
            ball.travelled += SPEED;
            CoppercaDisplays.move(world, ball.display, next);
            CoppercaDisplays.animate(world, ball.display, spin(ball.travelled / SPEED * SPIN), 1);
            if (ball.travelled >= ball.length) {
                CoppercaDisplays.particle(world, ParticleTypes.ITEM_SNOWBALL, next.x, next.y, next.z, 14, 0.3, 0.3, 0.3, 0.15);
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, next.x, next.y, next.z, 12, 0.3, 0.3, 0.3, 0.1);
                CoppercaDisplays.playSound(world, next, "minecraft:block.snow.break", 1.2F, 0.8F);
                CoppercaDisplays.discard(world, ball.display);
                balls.remove();
            }
        }
    }

    private static UUID snowball(ServerWorld world, Vec3d at) {
        UUID display = CoppercaDisplays.summonItem(world, at, Items.SNOWBALL, PupilBoss.FX_TAG, SIZE);
        CoppercaDisplays.billboard(world, display);
        return display;
    }

    // The snowball turned by angle in the viewer's plane (it's billboarded), so it rolls as it flies.
    private static AffineTransformation spin(double angle) {
        return new AffineTransformation(null, new Quaternionf().rotationZ((float) angle), new Vector3f(SIZE, SIZE, SIZE), null);
    }

    // Anyone this tick's stretch of its path passes close to.
    private static void hitPlayers(ServerWorld world, Ball ball, Vec3d next) {
        for (ServerPlayerEntity player : StructureBosses.fighters(world, next, SPEED + 3)) {
            Vec3d body = player.getPos().add(0, player.getHeight() / 2, 0);
            Vec3d step = next.subtract(ball.pos);
            double along = step.lengthSquared() < 1e-6 ? 0 : Math.clamp(body.subtract(ball.pos).dotProduct(step) / step.lengthSquared(), 0, 1);
            if (ball.hit.contains(player.getUuid()) || body.distanceTo(ball.pos.add(step.multiply(along))) > HIT_RADIUS + player.getWidth() / 2) {
                continue;
            }
            ball.hit.add(player.getUuid());
            if (world.getEntity(ball.pupil) instanceof LivingEntity pupil) {
                player.damage(world, world.getDamageSources().mobAttack(pupil), DAMAGE);
            }
            CoppercaDisplays.particle(world, ParticleTypes.ITEM_SNOWBALL, body.x, body.y, body.z, 12, 0.3, 0.4, 0.3, 0.1);
            CoppercaDisplays.playSound(world, body, "minecraft:entity.player.hurt_freeze", 1.2F, 1.2F);
        }
    }

    // This Pupil's fight is over: its lines and snowballs go.
    public static void clear(ServerWorld world, UUID pupil) {
        VOLLEYS.of(world).removeIf(volley -> volley.pupil.equals(pupil));
        BALLS.of(world).removeIf(ball -> {
            if (ball.pupil.equals(pupil)) {
                CoppercaDisplays.discard(world, ball.display);
                return true;
            }
            return false;
        });
    }

}
