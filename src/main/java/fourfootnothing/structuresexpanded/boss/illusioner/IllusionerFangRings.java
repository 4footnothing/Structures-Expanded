package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.boss.pupil.PupilFangSnowballs;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.EvokerFangsEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Phases 3-4, every 6s: a pattern of evoker fangs round the Illusioner, a different one each time (a ring, two rings, rings rippling
// outwards, a spiral, a six-pointed star). The pattern shows on the floor for 1.5s first (purple frost on every spot), then the fangs
// burst up (later ones wait longer: the fangs' own warmup). Each fang also shoots a snowball up (PupilFangSnowballs). Saved with the world.
final class IllusionerFangRings {

    private static final int PATTERNS = 5, PREVIEW = 30;
    private static final DustParticleEffect MARK = PupilFangSnowballs.MARK;
    private static final Map<UUID, Integer> NEXT = new HashMap<>(); // per Illusioner: its next pattern

    // A fang's spot (offset from the Illusioner) and how many ticks it waits.
    private record Fang(double dx, double dz, int delay) {
        static final Codec<Fang> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("dx").forGetter(Fang::dx),
                Codec.DOUBLE.fieldOf("dz").forGetter(Fang::dz),
                Codec.INT.fieldOf("delay").forGetter(Fang::delay)
        ).apply(instance, Fang::new));
    }

    private static final class Pending {
        static final Codec<Pending> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("owner").forGetter(p -> p.owner),
                Vec3d.CODEC.listOf().fieldOf("spots").forGetter(p -> p.spots),
                Fang.CODEC.listOf().fieldOf("fangs").forGetter(p -> p.fangs),
                Codec.INT.fieldOf("age").forGetter(p -> p.age)
        ).apply(instance, (owner, spots, fangs, age) -> {
            Pending p = new Pending(owner);
            p.spots.addAll(spots);
            p.fangs.addAll(fangs);
            p.age = age;
            return p;
        }));

        final UUID owner;
        final List<Vec3d> spots = new ArrayList<>();
        final List<Fang> fangs = new ArrayList<>();
        int age;

        Pending(UUID owner) {
            this.owner = owner;
        }
    }

    private static final SavedList<Pending> PENDING = new SavedList<>("illusioner_fang_rings", Pending.CODEC);

    static void register() { // loads the saved list's type at startup
    }

    static void cast(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        int pattern = NEXT.merge(fight.id, 1, Integer::sum) % PATTERNS;
        double turn = world.getRandom().nextDouble() * Math.PI * 2;
        List<Fang> fangs = new ArrayList<>();
        switch (pattern) {
            case 0 -> ring(fangs, 3, 12, turn, 0);
            case 1 -> {
                ring(fangs, 2.5, 9, turn, 0);
                ring(fangs, 5, 18, turn + 0.17, 8);
            }
            case 2 -> {
                for (int i = 0; i < 5; i++) {
                    ring(fangs, 2 + i * 1.6, 8 + i * 4, turn + i * 0.3, i * 4);
                }
            }
            case 3 -> {
                for (int arm = 0; arm < 3; arm++) {
                    for (int i = 0; i < 12; i++) {
                        double angle = turn + arm * 2 * Math.PI / 3 + i * 0.42, r = 1.5 + i * 0.6;
                        fangs.add(new Fang(Math.cos(angle) * r, Math.sin(angle) * r, i * 2));
                    }
                }
            }
            default -> {
                for (int point = 0; point < 6; point++) {
                    double angle = turn + point * Math.PI / 3;
                    for (int i = 0; i < 7; i++) {
                        double r = 1.5 + i * 1.1;
                        fangs.add(new Fang(Math.cos(angle) * r, Math.sin(angle) * r, i * 2));
                    }
                }
            }
        }
        PupilArena arena = fight.arena;
        Pending pending = new Pending(fight.id);
        for (Fang fang : fangs) {
            Vec3d at = arena.surface(boss.getX() + fang.dx(), boss.getZ() + fang.dz());
            if (arena.horizontalDistance(at) <= arena.radius - 1) {
                pending.spots.add(at);
                pending.fangs.add(fang);
            }
        }
        PENDING.of(world).add(pending);
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:entity.evoker.prepare_attack", 2.5F, 0.7F);
    }

    // count fangs evenly round a circle of this radius.
    private static void ring(List<Fang> fangs, double radius, int count, double turn, int delay) {
        for (int i = 0; i < count; i++) {
            double angle = turn + i * 2 * Math.PI / count;
            fangs.add(new Fang(Math.cos(angle) * radius, Math.sin(angle) * radius, delay));
        }
    }

    static void tick(ServerWorld world) {
        PENDING.of(world).removeIf(pending -> {
            if (SavedList.waits(world, pending.owner)) {
                return false;
            }
            int age = ++pending.age;
            if (age < PREVIEW) {
                if (age % 3 == 0) {
                    pending.spots.forEach(at -> CoppercaDisplays.particle(world, MARK, at.x, at.y + 0.15, at.z, 2, 0.15, 0.02, 0.15, 0));
                }
                return false;
            }
            LivingEntity owner = world.getEntity(pending.owner) instanceof LivingEntity living ? living : null;
            for (int i = 0; i < pending.spots.size() && owner != null; i++) {
                Vec3d at = pending.spots.get(i);
                Fang fang = pending.fangs.get(i);
                float yaw = (float) (MathHelper.atan2(fang.dz(), fang.dx()) * MathHelper.DEGREES_PER_RADIAN);
                world.spawnEntity(new EvokerFangsEntity(world, at.x, at.y, at.z, yaw, fang.delay(), owner));
            }
            if (owner != null) {
                CoppercaDisplays.playSound(world, owner.getPos(), "minecraft:entity.illusioner.cast_spell", 2F, 0.8F);
            }
            return true;
        });
    }

    static void clear(ServerWorld world, UUID owner) {
        NEXT.remove(owner);
        PENDING.of(world).removeIf(pending -> pending.owner.equals(owner));
    }

    static void clearAll() {
        NEXT.clear();
    }
}
