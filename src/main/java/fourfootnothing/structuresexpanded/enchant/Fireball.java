package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.RangedWeaponItem;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

// Fireball (bows + crossbows, not with Infinity; data/structuresexpanded/enchantment/fireball.json): fire charges are the only ammo
// (PlayerEntityMixin), shot as a normal arrow that explodes like a ghast fireball where it lands: damage, knockback and fire,
// but no broken blocks (PersistentProjectileEntityMixin). Ghasts killed by a player drop the book: 1%, +1% per Looting level.
public class Fireball {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("fireball"));
    private static final String TAG = "fireball_arrow";
    private static final float POWER = 1; // a ghast fireball's
    private static final float DROP_CHANCE = 0.01F, LOOTING_BONUS = 0.01F;

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (context.get(LootContextParameters.THIS_ENTITY) instanceof GhastEntity && context.get(LootContextParameters.ATTACKING_ENTITY) instanceof PlayerEntity player) {
                int looting = EnchantmentHelper.getEquipmentLevel(context.getWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), player);
                if (context.getRandom().nextFloat() < DROP_CHANCE + LOOTING_BONUS * looting) {
                    drops.add(LevelFiveBooks.book(context.getWorld().getRegistryManager(), KEY, 1));
                }
            }
        });
    }

    // A Fireball weapon's ammo: held fire charges first, then the inventory (like arrows); null for other weapons.
    @Nullable
    public static ItemStack ammo(PlayerEntity player, ItemStack weapon) {
        if (!(weapon.getItem() instanceof RangedWeaponItem) || EnchantLevels.level(weapon, KEY) == 0) {
            return null;
        }
        ItemStack held = RangedWeaponItem.getHeldProjectile(player, stack -> stack.isOf(Items.FIRE_CHARGE));
        if (!held.isEmpty()) {
            return held;
        }
        PlayerInventory inventory = player.getInventory();
        for (int i = 0; i < inventory.size(); i++) {
            if (inventory.getStack(i).isOf(Items.FIRE_CHARGE)) {
                return inventory.getStack(i);
            }
        }
        return player.isInCreativeMode() ? new ItemStack(Items.FIRE_CHARGE) : ItemStack.EMPTY;
    }

    public static boolean isCharge(ItemStack projectile) {
        return projectile.isOf(Items.FIRE_CHARGE);
    }

    // The arrow a fire charge is shot as: explodes on its first hit and can't be picked up.
    public static void arm(ProjectileEntity arrow) {
        arrow.addCommandTag(TAG);
        if (arrow instanceof PersistentProjectileEntity persistent) {
            persistent.pickupType = PersistentProjectileEntity.PickupPermission.DISALLOWED;
        }
    }

    // Hit a block or an entity: the blast is credited to the shooter (explosion damage source with the arrow's owner).
    public static void explode(PersistentProjectileEntity arrow) {
        if (arrow.isRemoved() || !arrow.getCommandTags().contains(TAG) || !(arrow.getWorld() instanceof ServerWorld world)) {
            return;
        }
        world.createExplosion(arrow, arrow.getX(), arrow.getY(), arrow.getZ(), POWER, true, World.ExplosionSourceType.NONE);
        arrow.discard();
    }
}
