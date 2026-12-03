package fourfootnothing.structuresexpanded.boss.slimeking;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.FlyingItemEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Projectiles that hit the Slime King's Guard sink into it and do no harm (EntityMixin): the item floats inside it for 15 s, then it's digested.
public final class SlimeKingBelly {

    static final String TAG = "slime_king_belly";
    private static final int DIGEST_TICKS = 300;
    private static final float SIZE = 0.6F;

    // offset: across his width / up his height, so it stays inside as he shrinks.
    private record Meal(UUID display, Vec3d offset, int[] left) {
    }

    private static final Map<UUID, List<Meal>> MEALS = new HashMap<>(); // guard -> what's in him

    private SlimeKingBelly() {
    }

    static void register() {
        CoppercaDisplays.registerTag(TAG); // orphan sweep after a restart
    }

    // EntityMixin, on the server: the projectile is gone, its item shows in his belly.
    public static void swallow(ServerWorld world, SlimeEntity guard, ProjectileEntity projectile) {
        ItemStack stack = projectile instanceof PersistentProjectileEntity arrow ? arrow.getItemStack()
                : projectile instanceof FlyingItemEntity item ? item.getStack() : ItemStack.EMPTY;
        projectile.discard();
        CoppercaDisplays.playSound(world, projectile.getPos(), "entity.slime.squish", 1.5F, 0.6F);
        if (stack.isEmpty()) {
            return;
        }
        Vec3d offset = new Vec3d(world.getRandom().nextDouble() * 0.5 - 0.25, 0.25 + world.getRandom().nextDouble() * 0.4, world.getRandom().nextDouble() * 0.5 - 0.25);
        UUID display = CoppercaDisplays.summonItem(world, at(guard, offset), stack.copyWithCount(1), TAG,
                CoppercaDisplays.transform(new float[] {SIZE, SIZE, SIZE}, new float[] {0, 0, 0}, world.getRandom().nextDouble() * 360), 1);
        MEALS.computeIfAbsent(guard.getUuid(), id -> new ArrayList<>()).add(new Meal(display, offset, new int[] {DIGEST_TICKS}));
    }

    // Every tick of the guard: what's inside moves with him until it's digested.
    static void tick(SlimeEntity guard, ServerWorld world) {
        List<Meal> meals = MEALS.get(guard.getUuid());
        if (meals == null) {
            return;
        }
        meals.removeIf(meal -> {
            if (--meal.left()[0] > 0) {
                CoppercaDisplays.move(world, meal.display(), at(guard, meal.offset()));
                return false;
            }
            Vec3d at = at(guard, meal.offset());
            CoppercaDisplays.particle(world, ParticleTypes.ITEM_SLIME, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.05);
            CoppercaDisplays.discard(world, meal.display());
            return true;
        });
    }

    private static Vec3d at(SlimeEntity guard, Vec3d offset) {
        return guard.getPos().add(offset.x * guard.getWidth(), offset.y * guard.getHeight(), offset.z * guard.getWidth());
    }

    // He's gone: so is what he ate.
    static void end(UUID guard, ServerWorld world) {
        List<Meal> meals = MEALS.remove(guard);
        if (meals != null) {
            meals.forEach(meal -> CoppercaDisplays.discard(world, meal.display()));
        }
    }

    static void clear() {
        MEALS.clear(); // displays left behind go in the orphan sweep
    }
}
