package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import net.minecraft.entity.mob.EvokerFangsEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Phases 3-4, every 3.5s: evoker fangs burst up round the Illusioner in a pattern that changes each time (a ring, two rings, rings
// rippling outwards, a spiral, a six-pointed star). Each fang also shoots a snowball up (PupilFangSnowballs via EvokerFangsEntityMixin).
// The pattern is laid out at once; later fangs just wait longer (the fangs' own warmup).
final class IllusionerFangRings {

    private static final int PATTERNS = 5;
    private static final Map<UUID, Integer> NEXT = new HashMap<>(); // per Illusioner: its next pattern

    // A fang's spot (offset from the Illusioner) and how many ticks it waits.
    private record Fang(double dx, double dz, int delay) {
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
        for (Fang fang : fangs) {
            Vec3d at = arena.surface(boss.getX() + fang.dx(), boss.getZ() + fang.dz());
            if (arena.horizontalDistance(at) > arena.radius - 1) {
                continue;
            }
            float yaw = (float) (MathHelper.atan2(fang.dz(), fang.dx()) * MathHelper.DEGREES_PER_RADIAN);
            world.spawnEntity(new EvokerFangsEntity(world, at.x, at.y, at.z, yaw, fang.delay(), boss));
        }
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:entity.evoker.prepare_attack", 2.5F, 0.7F);
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:entity.illusioner.cast_spell", 2F, 0.8F);
    }

    // count fangs evenly round a circle of this radius.
    private static void ring(List<Fang> fangs, double radius, int count, double turn, int delay) {
        for (int i = 0; i < count; i++) {
            double angle = turn + i * 2 * Math.PI / count;
            fangs.add(new Fang(Math.cos(angle) * radius, Math.sin(angle) * radius, delay));
        }
    }

    static void clear(UUID owner) {
        NEXT.remove(owner);
    }

    static void clearAll() {
        NEXT.clear();
    }
}
