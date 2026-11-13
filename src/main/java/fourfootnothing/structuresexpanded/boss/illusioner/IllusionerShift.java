package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

// (The Illusioner's Pupil changes phase the same way, PupilBoss.) Between phases the fight stops (IllusionerBoss: nothing attacks, its evokers freeze) and the Illusioner goes through its change:
// it spins up into the air inside a rising spiral of frost and light, gathers a ring of ice round it, bursts (flash, boom, screen
// shake, a shockwave of snow rolling out across the whole arena) and floats back down.
public final class IllusionerShift {

    public static final int TICKS = 80, BURST = 42;
    private static final int RISE = 30, FALL = 62, LANDING = 14;
    private static final double LIFT = 5;
    private static final DustParticleEffect BLUE = CoppercaDisplays.dust(0x3A7BFF, 1.5F), WHITE = CoppercaDisplays.dust(0xF2FBFF, 1.3F),
            DARK = CoppercaDisplays.dust(0x101A3A, 1.4F);

    // Every tick of a change, from age 1; from = where it stood when the change began.
    public static void tick(ServerWorld world, MobEntity boss, PupilArena arena, int age, Vec3d from) {
        tick(world, boss, arena, age, from, FALL);
    }

    // fall: the age it starts floating back down (phase 4's change holds it up until its arms are out).
    static void tick(ServerWorld world, MobEntity boss, PupilArena arena, int age, Vec3d from, int fall) {
        int land = fall + LANDING;
        if (age > land + 4) {
            return;
        }
        double height = age <= RISE ? CoppercaDisplays.smooth(age / (double) RISE) * LIFT
                : age < fall ? LIFT + Math.sin((age - RISE) * 0.3) * 0.2 : age < land ? LIFT * (1 - CoppercaDisplays.smooth((age - fall) / (double) (land - fall))) : 0;
        boss.refreshPositionAndAngles(from.x, from.y + height, from.z, boss.getYaw() + (age < BURST ? 12 + age * 0.6F : 4), 0);
        boss.setBodyYaw(boss.getYaw());
        boss.setHeadYaw(boss.getYaw());
        boss.setVelocity(Vec3d.ZERO);
        Vec3d at = boss.getPos();
        if (age == 1) {
            CoppercaDisplays.playSound(world, at, "minecraft:entity.illusioner.prepare_mirror", 5F, 0.5F);
            CoppercaDisplays.playSound(world, at, "minecraft:block.beacon.activate", 4F, 0.6F);
        }
        if (age < BURST) { // three arms of frost winding up round it, a column of light
            for (int arm = 0; arm < 3; arm++) {
                for (int i = 0; i < 8; i++) {
                    double t = i / 8.0, angle = age * 0.35 + arm * 2 * Math.PI / 3 + t * 2 * Math.PI, r = 2.2 - t * 1.2;
                    CoppercaDisplays.particle(world, arm == 0 ? BLUE : arm == 1 ? WHITE : DARK, at.x + Math.cos(angle) * r, from.y + t * (height + 3), at.z + Math.sin(angle) * r);
                }
            }
            CoppercaDisplays.particle(world, ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 3, 0.2, 2, 0.2, 0.02);
            if (age % 6 == 0) {
                CoppercaDisplays.playSound(world, at, "minecraft:block.amethyst_block.chime", 4F, 0.5F + age * 0.03F);
            }
        }
        if (age >= RISE && age < BURST) { // a ring of ice drawing in round it
            double r = 4 - (age - RISE) * 0.3;
            for (int i = 0; i < 24; i++) {
                double angle = i * Math.PI / 12 + age * 0.2;
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x + Math.cos(angle) * r, at.y + 1, at.z + Math.sin(angle) * r, 1, 0, 0, 0, 0);
            }
        }
        if (age == BURST) {
            CoppercaDisplays.particle(world, ParticleTypes.FLASH, at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
            CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 1, at.z, 2, 0.5, 0.5, 0.5, 0);
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 1, at.z, 200, 1, 1, 1, 0.8);
            CoppercaDisplays.particle(world, ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 80, 0.5, 0.5, 0.5, 0.6);
            CoppercaDisplays.playSound(world, at, "minecraft:entity.generic.explode", 6F, 0.5F);
            CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 6F, 0.4F);
            CoppercaDisplays.playSound(world, at, "minecraft:entity.illusioner.cast_spell", 6F, 0.5F);
            CoppercaDisplays.playSound(world, at, "minecraft:item.trident.thunder", 3F, 1.2F);
            CoppercaGuards.shake(world, arena.centre, 20, 1F);
        }
        if (age > BURST && age <= BURST + 24) { // the shockwave rolling out across the arena
            double r = (age - BURST) * arena.radius / 24.0;
            int points = (int) (r * 3) + 12;
            for (int i = 0; i < points; i++) {
                double angle = i * 2 * Math.PI / points;
                double x = from.x + Math.cos(angle) * r, z = from.z + Math.sin(angle) * r;
                CoppercaDisplays.particle(world, i % 3 == 0 ? BLUE : ParticleTypes.SNOWFLAKE, x, arena.floorY + 1.2, z, 1, 0, 0.2, 0, 0.02);
            }
        }
        if (age == land) {
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 0.2, at.z, 60, 1.5, 0.1, 1.5, 0.15);
            CoppercaDisplays.playSound(world, at, "minecraft:entity.illusioner.mirror_move", 4F, 0.6F);
        }
    }
}
