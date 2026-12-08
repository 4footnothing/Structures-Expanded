package fourfootnothing.structuresexpanded.boss.pupil;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.EvokerFangsEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.UUID;

// The Illusioner's Pupil's (and The Illusioner's) evoker fangs: each one that comes up also shoots a snowball up out of the ground, which falls back
// down near it (BossProjectiles): 6 damage to anyone it hits on the way up or down (EvokerFangsEntityMixin calls this).
public final class PupilFangSnowballs {

    private static final double UP = 0.85, DRIFT = 0.08, GRAVITY = 0.06;
    private static final float SIZE = 0.9F, DAMAGE = 6;
    private static final int WARNING = 30; // ticks the Pupil's fangs wait longer than vanilla's, their spots marked (the Illusioner's patterns mark their own)
    public static final DustParticleEffect MARK = CoppercaDisplays.dust(0xB48CFF, 1.1F); // purple frost

    private static final BossProjectiles.Kind SNOWBALL = BossProjectiles.kind("pupil_fang_snowball", (world, owner, player, impact, data) -> {
        player.damage(world, owner instanceof LivingEntity living ? world.getDamageSources().mobAttack(living) : world.getDamageSources().magic(), DAMAGE);
        burst(world, impact); // a hit bursts too
    }, (world, owner, impact, data) -> burst(world, impact));

    static void register() { // loads the throw kind at startup
    }

    // EvokerFangsEntityMixin, when a fang is made.
    public static int extraWarmup(LivingEntity owner) {
        return owner instanceof MobEntity pupil && PupilBoss.isPupil(pupil) ? WARNING : 0;
    }

    // Every tick a fang still waits: the Pupil's show where they will come up.
    public static void warn(EvokerFangsEntity fangs) {
        if (fangs.getWorld() instanceof ServerWorld world && world.getTime() % 3 == 0 && fangs.getOwner() instanceof MobEntity pupil && PupilBoss.isPupil(pupil)) {
            CoppercaDisplays.particle(world, MARK, fangs.getX(), fangs.getY() + 0.15, fangs.getZ(), 2, 0.15, 0.02, 0.15, 0);
        }
    }

    public static void onRise(EvokerFangsEntity fangs) {
        if (!(fangs.getWorld() instanceof ServerWorld world) || !(fangs.getOwner() instanceof MobEntity pupil) || !(PupilBoss.isPupil(pupil) || IllusionerBoss.isIllusioner(pupil))) {
            return;
        }
        Random random = world.getRandom();
        Vec3d from = fangs.getPos().add(0, 0.3, 0);
        Vec3d velocity = new Vec3d((random.nextDouble() - 0.5) * DRIFT * 2, UP, (random.nextDouble() - 0.5) * DRIFT * 2);
        UUID display = BossProjectiles.summonItem(world, from, new ItemStack(Items.SNOWBALL), SIZE);
        CoppercaDisplays.billboard(world, display);
        BossProjectiles.launch(world, SNOWBALL, pupil, new NbtCompound(), display, SIZE, 0, from, velocity, GRAVITY, false);
        CoppercaDisplays.particle(world, ParticleTypes.ITEM_SNOWBALL, from.x, from.y, from.z, 4, 0.2, 0.1, 0.2, 0.1);
        if (random.nextInt(4) == 0) { // a line of 16 fangs shouldn't be 16 sounds at once
            CoppercaDisplays.playSound(world, from, "minecraft:entity.snowball.throw", 1F, 0.7F);
        }
    }

    private static void burst(ServerWorld world, Vec3d at) {
        CoppercaDisplays.particle(world, ParticleTypes.ITEM_SNOWBALL, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.12);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.06);
    }
}
