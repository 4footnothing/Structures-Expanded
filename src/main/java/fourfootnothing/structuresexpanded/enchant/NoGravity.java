package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

// No Gravity (bows + crossbows; data/structuresexpanded/enchantment/no_gravity.json, crafted): arrows fly straight with no drop.
// Air still slows them, so gravity returns after 10 s or a miss would hang in the air forever (flying arrows never despawn).
// Book: pillagers 2%, plain skeletons 0.5% (not strays, bogged or wither skeletons), player kills only.
public class NoGravity {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("no_gravity"));
    private static final String TAG = "no_gravity_arrow";
    private static final int FLIGHT_TICKS = 200;
    private static final float PILLAGER_CHANCE = 0.02F, SKELETON_CHANCE = 0.005F;

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            Object mob = context.get(LootContextParameters.THIS_ENTITY);
            float chance = mob instanceof PillagerEntity ? PILLAGER_CHANCE : mob instanceof SkeletonEntity ? SKELETON_CHANCE : 0;
            if (context.get(LootContextParameters.ATTACKING_ENTITY) instanceof PlayerEntity && context.getRandom().nextFloat() < chance) {
                drops.add(LevelFiveBooks.book(context.getWorld().getRegistryManager(), KEY, 1));
            }
        });
    }

    public static void arm(ItemStack weapon, ProjectileEntity arrow) {
        if (EnchantLevels.level(weapon, KEY) > 0) {
            arrow.setNoGravity(true);
            arrow.addCommandTag(TAG);
        }
    }

    public static void tick(PersistentProjectileEntity arrow) {
        if (arrow.hasNoGravity() && arrow.age > FLIGHT_TICKS && arrow.getCommandTags().contains(TAG)) {
            arrow.setNoGravity(false);
        }
    }
}
