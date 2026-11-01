package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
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
import net.minecraft.world.explosion.Explosion;
import net.minecraft.world.explosion.ExplosionBehavior;
import org.jetbrains.annotations.Nullable;

// Fireball I-III (bows + crossbows, not with Infinity or Piercing; data/structuresexpanded/enchantment/fireball.json): fire charges are the
// only ammo (PlayerEntityMixin), shot as a normal arrow that explodes like a ghast fireball where it lands: damage, knockback and fire,
// but no broken blocks (PersistentProjectileEntityMixin). Each level past I: 1.5x damage, 1.2x radius, and crossbows load slower
// (CrossbowItemMixin). Ghasts killed by a player drop the I book: 1%, +1% per Looting level; two of a level make the next on an anvil.
public class Fireball {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("fireball"));
    private static final String TAG = "fireball_arrow";
    private static final int MAX_LEVEL = 3;
    private static final float POWER = 1; // a ghast fireball's
    private static final float DAMAGE_PER_LEVEL = 1.5F, RADIUS_PER_LEVEL = 1.2F;
    private static final float[] SLOWER = {0, 0.5F, 0.75F}, SLOWER_MULTISHOT = {0, 0.1F, 0.2F}; // extra share of a crossbow's base charge time, by level - 1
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

    // Multiplies a crossbow's base charge time, so Quick Charge (which takes off a flat time) still can't hide the cost.
    public static float chargeTime(ItemStack crossbow) {
        int level = level(crossbow);
        return level == 0 ? 1 : 1 + SLOWER[level - 1] + (EnchantLevels.level(crossbow, Enchantments.MULTISHOT) > 0 ? SLOWER_MULTISHOT[level - 1] : 0);
    }

    private static int level(ItemStack weapon) {
        return Math.min(EnchantLevels.level(weapon, KEY), MAX_LEVEL);
    }

    // Hit a block or an entity: the blast is credited to the shooter (explosion damage source with the arrow's owner).
    public static void explode(PersistentProjectileEntity arrow) {
        if (arrow.isRemoved() || !arrow.getCommandTags().contains(TAG) || !(arrow.getWorld() instanceof ServerWorld world)) {
            return;
        }
        ItemStack weapon = arrow.getWeaponStack();
        int steps = weapon == null ? 0 : Math.max(level(weapon) - 1, 0);
        float radius = (float) Math.pow(RADIUS_PER_LEVEL, steps), damage = (float) Math.pow(DAMAGE_PER_LEVEL, steps);
        world.createExplosion(arrow, Explosion.createDamageSource(world, arrow), new ExplosionBehavior() {
            @Override
            public float calculateDamage(Explosion explosion, Entity entity, float amount) {
                return super.calculateDamage(explosion, entity, amount) * damage / radius; // power alone would raise damage with the radius
            }
        }, arrow.getX(), arrow.getY(), arrow.getZ(), POWER * radius, true, World.ExplosionSourceType.NONE);
        arrow.discard();
    }
}
