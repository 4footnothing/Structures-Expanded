package fourfootnothing.structuresexpanded.boss.withered;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

// Between phases: he stops (AI off, can't be hurt) in a rising spiral while the fog goes dark, then a shockwave of black smoke
// and soul fire throws everyone near back. Going into phase 3 his skulls drop off as skeletons at the blast.
class WitheredPhaseShift {

    private static final int TICKS = 45, BLAST = 30, RING_POINTS = 40, DARKNESS_TICKS = 70;
    private static final double DARKNESS_RANGE = 24, PUSH_RANGE = 7, PUSH = 1.3, LIFT = 0.45, RING_SPEED = 0.8;

    static void start(MobEntity boss, ServerWorld world, WitheredBoss.Fight fight) {
        fight.shift = TICKS;
        boss.setAiDisabled(true);
        boss.setInvulnerable(true);
        boss.getNavigation().stop();
        for (ServerPlayerEntity player : StructureBosses.fighters(world, boss.getPos(), DARKNESS_RANGE)) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, DARKNESS_TICKS, 0, false, false));
        }
        CoppercaDisplays.playSound(world, boss.getPos(), "entity.wither.ambient", 2F, 0.5F);
        CoppercaDisplays.playSound(world, boss.getPos(), "block.respawn_anchor.charge", 1.5F, 0.5F);
    }

    static void tick(MobEntity boss, ServerWorld world, WitheredBoss.Fight fight) {
        int age = TICKS - fight.shift;
        Vec3d pos = boss.getPos();
        if (age < BLAST) {
            WitheredSpiral.draw(world, pos, age, 1.8 - age * 0.03, 3.6); // tightening round him
            CoppercaDisplays.particle(world, ParticleTypes.SOUL, pos.x, pos.y + 1.2, pos.z, 2, 0.4, 0.8, 0.4, 0.02);
        } else if (age == BLAST) {
            blast(boss, world, fight, pos);
        } else {
            double radius = (age - BLAST) * RING_SPEED;
            for (int i = 0; i < RING_POINTS; i++) {
                double angle = i * Math.PI * 2 / RING_POINTS;
                double x = pos.x + Math.cos(angle) * radius, z = pos.z + Math.sin(angle) * radius;
                CoppercaDisplays.particle(world, i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : WitheredSpiral.BLACK, x, pos.y + 0.2, z);
            }
        }
        if (--fight.shift == 0) {
            boss.setAiDisabled(false);
            boss.setInvulnerable(false);
        }
    }

    private static void blast(MobEntity boss, ServerWorld world, WitheredBoss.Fight fight, Vec3d pos) {
        CoppercaDisplays.playSound(world, pos, "entity.generic.explode", 2F, 0.6F);
        CoppercaDisplays.playSound(world, pos, "entity.wither.break_block", 1.5F, 0.5F);
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 1, pos.z, 1, 0, 0, 0, 0);
        CoppercaDisplays.particle(world, ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1.2, pos.z, 80, 1, 1, 1, 0.12);
        CoppercaDisplays.particle(world, ParticleTypes.SOUL_FIRE_FLAME, pos.x, pos.y + 1.2, pos.z, 50, 0.6, 1, 0.6, 0.15);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, pos, PUSH_RANGE)) {
            Vec3d away = player.getPos().subtract(pos).multiply(1, 0, 1);
            away = away.lengthSquared() < 1.0E-4 ? new Vec3d(1, 0, 0) : away.normalize();
            player.setVelocity(away.x * PUSH, LIFT, away.z * PUSH);
            player.velocityModified = true;
        }
        if (fight.phase == 3 && !boss.getCommandTags().contains(WitheredBoss.SPLIT_TAG)) {
            WitheredSkulls.split(boss, world, fight, StructureBosses.nearestFighter(world, pos, StructureBosses.FIGHT_RANGE));
        }
    }
}
