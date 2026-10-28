package fourfootnothing.structuresexpanded.naturesfollowers;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.enchant.EnchantLevels;
import fourfootnothing.structuresexpanded.enchant.Fertiliser;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;

// The glow berry Nature's Followers: zombies tagged natures_followers_glow-berry, 4-6 in each house (StructureResidents).
// Equipped the first time they load, after vanilla's spawn setup (which could swap the sword or enchant the armour): moss-green
// leather, a glow-berry helmet, Fertiliser IV boots and a wooden Sharpness X + Nature's Wrath sword, none of it dropped
// (their drops: loot_table/entities/natures_followers_glow_berry), 2x zombie health. Burning arrows and Fire Aspect hits do
// 2x damage to them (LivingEntityMixin); their hits make players glow.
public class NaturesFollowers {

    public static final String TAG = "natures_followers_glow-berry";
    private static final String EQUIPPED_TAG = "natures_followers_equipped";
    public static final RegistryKey<Enchantment> NATURES_WRATH = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("natures_wrath"));
    private static final String LOOT_TABLE = "structuresexpanded:entities/natures_followers_glow_berry";
    private static final int MOSS = 0x596E2D, GLOW_BERRY = 0xF9A03F;
    private static final double HEALTH = 40; // twice a zombie's
    private static final int GLOWING_TICKS = 100;
    private static final float FIRE_MULTIPLIER = 2.0F;

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof ZombieEntity zombie && zombie.getCommandTags().contains(TAG) && zombie.addCommandTag(EQUIPPED_TAG)) {
                equip(zombie, world);
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (!blocked && entity instanceof PlayerEntity && source.getAttacker() instanceof ZombieEntity zombie && zombie.getCommandTags().contains(TAG)) {
                entity.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, GLOWING_TICKS), zombie);
            }
        });
    }

    // A resident as the structure saves it; the rest comes on first load.
    public static NbtCompound resident() {
        NbtCompound nbt = new NbtCompound();
        nbt.putString("id", "minecraft:zombie");
        NbtList tags = new NbtList();
        tags.add(NbtString.of(TAG));
        nbt.put("Tags", tags);
        nbt.putString("DeathLootTable", LOOT_TABLE);
        return nbt;
    }

    private static void equip(ZombieEntity zombie, ServerWorld world) {
        Registry<Enchantment> enchantments = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        ItemStack boots = leather(Items.LEATHER_BOOTS, MOSS);
        boots.addEnchantment(enchantments.getOrThrow(Fertiliser.KEY), 4);
        ItemStack sword = new ItemStack(Items.WOODEN_SWORD);
        sword.addEnchantment(enchantments.getOrThrow(Enchantments.SHARPNESS), 10);
        sword.addEnchantment(enchantments.getOrThrow(NATURES_WRATH), 1);
        zombie.setBaby(false);
        zombie.equipStack(EquipmentSlot.HEAD, leather(Items.LEATHER_HELMET, GLOW_BERRY));
        zombie.equipStack(EquipmentSlot.CHEST, leather(Items.LEATHER_CHESTPLATE, MOSS));
        zombie.equipStack(EquipmentSlot.LEGS, leather(Items.LEATHER_LEGGINGS, MOSS));
        zombie.equipStack(EquipmentSlot.FEET, boots);
        zombie.equipStack(EquipmentSlot.MAINHAND, sword);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            zombie.setEquipmentDropChance(slot, 0.0F);
        }
        zombie.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(HEALTH);
        zombie.setHealth(zombie.getMaxHealth());
        zombie.setPersistent();
    }

    private static ItemStack leather(Item item, int colour) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(colour));
        return stack;
    }

    // Burning arrows (Flame) and Fire Aspect melee hits do double damage to them.
    public static float damage(LivingEntity target, DamageSource source, float amount) {
        if (!target.getCommandTags().contains(TAG)) {
            return amount;
        }
        boolean burningArrow = source.getSource() instanceof PersistentProjectileEntity arrow && arrow.isOnFire();
        ItemStack weapon = source.getWeaponStack();
        boolean fireAspect = source.getSource() == source.getAttacker() && weapon != null && EnchantLevels.level(weapon, Enchantments.FIRE_ASPECT) > 0;
        return burningArrow || fireAspect ? amount * FIRE_MULTIPLIER : amount;
    }
}
