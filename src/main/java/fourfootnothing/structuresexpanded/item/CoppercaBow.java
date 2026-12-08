package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.copperca.ArrowTrailEvents;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

// The Bow Of Copperca: built-in Punch V on a full charge (a critical arrow; Copperca's own shots too, not his phase 3 rods).
// Weaker shots only get the Punch enchanted on it (I / II).
public final class CoppercaBow {

    public static final Identifier MODEL = Structuresexpanded.id("copperca_bow");
    private static final float FULL_CHARGE_PUNCH = 5;

    private CoppercaBow() {
    }

    public static float knockback(PersistentProjectileEntity arrow, float knockback) {
        ItemStack weapon = arrow.getWeaponStack();
        if (weapon == null || !MODEL.equals(weapon.get(DataComponentTypes.ITEM_MODEL))) {
            return knockback;
        }
        boolean full = arrow.isCritical() || arrow.getOwner() instanceof LivingEntity owner && CoppercaOrbitEvents.isCopperca(owner)
                && !arrow.getCommandTags().contains(ArrowTrailEvents.ROD_TAG);
        return full ? Math.max(knockback, FULL_CHARGE_PUNCH) : knockback;
    }
}
