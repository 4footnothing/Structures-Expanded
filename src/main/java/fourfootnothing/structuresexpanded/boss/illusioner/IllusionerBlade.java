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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// Phase 2, every 30s: a giant ice blade grows from the arena's middle out to its edge, knee high, then slices once round the arena
// clockwise (seen from above) in 6s. Jump it: anyone it catches takes 3 hearts and is frozen for 5s (Frozen; not while Heated Up).
final class IllusionerBlade {

    private static final int FORM = 30, SWEEP = 120;
    private static final float HEIGHT = 0.95F, THICK = 0.3F, LIFT = 0.15F;
    private static final float DAMAGE = 6;
    private static final int FREEZE_TICKS = 100;
    private static final BlockState CORE = Blocks.BLUE_ICE.getDefaultState(), EDGE = Blocks.ICE.getDefaultState();
    private static final DustParticleEffect WARN = CoppercaDisplays.dust(0xBFEFFF, 1.2F);

    private static final class Blade {
        final ServerWorld world;
        final UUID owner;
        final Vec3d centre;
        final double length, start;
        final UUID core, edge;
        final Set<UUID> hit = new HashSet<>();
        double angle; // atan2(dz, dx): growing = clockwise from above
        int age;

        Blade(ServerWorld world, UUID owner, Vec3d centre, double length, double start, UUID core, UUID edge) {
            this.world = world;
            this.owner = owner;
            this.centre = centre;
            this.length = length;
            this.start = start;
            this.angle = start;
            this.core = core;
            this.edge = edge;
        }
    }

    private static final List<Blade> BLADES = new ArrayList<>();

    static void start(ServerWorld world, LivingEntity boss, PupilArena arena) {
        Vec3d centre = arena.surface(arena.centre.x, arena.centre.z);
        double start = world.getRandom().nextDouble() * Math.PI * 2, length = arena.radius - 0.5;
        UUID core = CoppercaDisplays.summonBlock(world, centre, CORE, IllusionerBoss.FX_TAG, shape(0.1, start, 1), 1);
        UUID edge = CoppercaDisplays.summonBlock(world, centre, EDGE, IllusionerBoss.FX_TAG, shape(0.1, start, 0), 1);
        CoppercaDisplays.animate(world, core, shape(length, start, 1), FORM);
        CoppercaDisplays.animate(world, edge, shape(length, start, 0), FORM);
        BLADES.add(new Blade(world, boss.getUuid(), centre, length, start, core, edge));
        CoppercaDisplays.playSound(world, centre, "minecraft:item.trident.riptide_3", 4F, 0.6F);
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.illusioner.prepare_mirror", 4F, 0.7F);
    }

    // The blade along an angle (atan2 convention), its pivot at the display; core = the thick blue middle, else the clear taller edge.
    private static AffineTransformation shape(double length, double angle, int core) {
        float h = core == 1 ? HEIGHT : HEIGHT + 0.15F, t = core == 1 ? THICK : THICK * 0.45F;
        return CoppercaDisplays.transform(new float[] {(float) length, h, t}, new float[] {0, LIFT - (core == 1 ? 0 : 0.05F), -t / 2}, -angle);
    }

    static void tick(ServerWorld world) {
        BLADES.removeIf(blade -> {
            if (blade.world != world) {
                return false;
            }
            int age = ++blade.age;
            if (age < FORM) { // where it will sweep: a pale ring at its tip, rumbling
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
            blade.angle = blade.start + 2 * Math.PI * (age - FORM + 1) / SWEEP;
            CoppercaDisplays.animate(world, blade.core, shape(blade.length, blade.angle, 1), 1);
            CoppercaDisplays.animate(world, blade.edge, shape(blade.length, blade.angle, 0), 1);
            Vec3d tip = blade.centre.add(Math.cos(blade.angle) * blade.length, LIFT + HEIGHT / 2, Math.sin(blade.angle) * blade.length);
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, tip.x, tip.y, tip.z, 6, 0.3, 0.3, 0.3, 0.05);
            for (int i = 0; i < 6; i++) {
                double r = world.getRandom().nextDouble() * blade.length;
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, blade.centre.x + Math.cos(blade.angle) * r, blade.centre.y + 0.2, blade.centre.z + Math.sin(blade.angle) * r, 1, 0.1, 0.05, 0.1, 0.01);
            }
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
                    if (world.getEntity(blade.owner) instanceof LivingEntity boss) {
                        player.damage(world, world.getDamageSources().mobAttack(boss), DAMAGE);
                    }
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
            CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, CORE), blade.centre.x + Math.cos(blade.angle) * r,
                    blade.centre.y + 0.6, blade.centre.z + Math.sin(blade.angle) * r, 6, 0.3, 0.3, 0.3, 0.1);
        }
        CoppercaDisplays.playSound(world, blade.centre, "minecraft:block.glass.break", 4F, 0.5F);
        CoppercaDisplays.discard(world, blade.core);
        CoppercaDisplays.discard(world, blade.edge);
    }

    static void clear(ServerWorld world, UUID owner) {
        BLADES.removeIf(blade -> {
            if (blade.owner.equals(owner)) {
                CoppercaDisplays.discard(world, blade.core);
                CoppercaDisplays.discard(world, blade.edge);
                return true;
            }
            return false;
        });
    }

    static void clearAll() {
        BLADES.clear();
    }
}
