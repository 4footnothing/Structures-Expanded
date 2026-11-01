package fourfootnothing.structuresexpanded.mixin.item;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import fourfootnothing.structuresexpanded.enchant.Fireball;
import fourfootnothing.structuresexpanded.enchant.NoGravity;
import fourfootnothing.structuresexpanded.enchant.RandomTip;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.RangedWeaponItem;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(RangedWeaponItem.class)
public abstract class RangedWeaponItemMixin {

    // Each arrow a bow / crossbow shoots (crossbows hand fireworks off before this): Fireball's fire charges become exploding arrows,
    // Random Tip swaps the arrow for a random one (a swapped arrow can't be picked up, so arrows can't be turned into tipped ones),
    // No Gravity takes the drop off either kind.
    @WrapMethod(method = "createArrowEntity")
    private ProjectileEntity structuresexpanded$specialArrows(World world, LivingEntity shooter, ItemStack weapon, ItemStack projectile, boolean critical,
                                                             Operation<ProjectileEntity> original) {
        if (Fireball.isCharge(projectile)) {
            ProjectileEntity arrow = original.call(world, shooter, weapon, new ItemStack(Items.ARROW), critical);
            Fireball.arm(arrow);
            NoGravity.arm(weapon, arrow);
            return arrow;
        }
        ItemStack tip = RandomTip.pick(weapon, projectile, world.getRandom());
        ProjectileEntity arrow = original.call(world, shooter, weapon, tip, critical);
        if (tip != projectile && !ItemStack.areItemsAndComponentsEqual(tip, projectile) && arrow instanceof PersistentProjectileEntity persistent
                && persistent.pickupType == PersistentProjectileEntity.PickupPermission.ALLOWED) {
            persistent.pickupType = PersistentProjectileEntity.PickupPermission.CREATIVE_ONLY;
        }
        NoGravity.arm(weapon, arrow);
        return arrow;
    }
}
