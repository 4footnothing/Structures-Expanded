package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ArrowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Unit;
import net.minecraft.util.math.random.Random;

import java.util.List;

// Random Tip (bows + crossbows, not with Infinity; data/structuresexpanded/enchantment/random_tip.json, crafted from a book and the 8 arrows).
// Each arrow shot (every multishot arrow too) becomes one of 8 at random: spectral, plain or tipped with Poison, Harming, Slowness,
// Swiftness, Regeneration or Healing. Still uses up the arrows you have; fireworks are shot as they are (RangedWeaponItemMixin).
public class RandomTip {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("random_tip"));
    private static final List<RegistryEntry<Potion>> TIPS = List.of(Potions.POISON, Potions.HARMING, Potions.SLOWNESS, Potions.SWIFTNESS, Potions.REGENERATION, Potions.HEALING);

    // The arrow to shoot instead, or the projectile itself when it isn't an arrow or the weapon lacks Random Tip.
    public static ItemStack pick(ItemStack weapon, ItemStack projectile, Random random) {
        if (!(projectile.getItem() instanceof ArrowItem) || EnchantLevels.level(weapon, KEY) == 0) {
            return projectile;
        }
        int roll = random.nextInt(TIPS.size() + 2);
        ItemStack arrow = roll == 0 ? new ItemStack(Items.SPECTRAL_ARROW) : roll == 1 ? new ItemStack(Items.ARROW)
                : PotionContentsComponent.createStack(Items.TIPPED_ARROW, TIPS.get(roll - 2));
        if (projectile.contains(DataComponentTypes.INTANGIBLE_PROJECTILE)) {
            arrow.set(DataComponentTypes.INTANGIBLE_PROJECTILE, Unit.INSTANCE); // multishot copies stay unpickable
        }
        return arrow;
    }
}
