package fourfootnothing.structuresexpanded.boss.slimeking;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

// Projectiles that hit the Slime King's Guard sink into it and are gone (EntityMixin): no harm, and each heals him 1% of his max health,
// never past the top of his phase (SlimeKingBoss.feed).
public final class SlimeKingBelly {

    static final String TAG = "slime_king_belly"; // item displays from before Dec 6 (projectiles used to float inside him)

    private SlimeKingBelly() {
    }

    static void register() {
        CoppercaDisplays.registerTag(TAG); // orphan sweep clears the old displays
    }

    // EntityMixin, on the server.
    public static void swallow(ServerWorld world, SlimeEntity guard, ProjectileEntity projectile) {
        Vec3d at = projectile.getPos();
        projectile.discard();
        CoppercaDisplays.playSound(world, at, "entity.slime.squish", 1.5F, 0.6F);
        if (SlimeKingBoss.feed(guard)) {
            CoppercaDisplays.particle(world, ParticleTypes.HEART, guard.getX(), guard.getBodyY(0.8), guard.getZ(), 2, 0.4, 0.2, 0.4, 0);
        }
    }
}
