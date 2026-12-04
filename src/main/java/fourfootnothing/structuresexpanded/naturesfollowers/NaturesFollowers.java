package fourfootnothing.structuresexpanded.naturesfollowers;

import fourfootnothing.structuresexpanded.LoadedEntities;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.enchant.EnchantLevels;
import fourfootnothing.structuresexpanded.enchant.Fertiliser;
import fourfootnothing.structuresexpanded.item.UniqueWeapons;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.AffineTransformation;
import org.joml.Vector3f;

import java.util.List;

// Nature's Followers: zombies placed in their sect's house template (FollowerSect has what differs; StructureEntityFixes gives them DeathLootTable).
// Equipped the first time they load, after vanilla's spawn setup (which could swap the sword or enchant the armour): moss-green
// leather, a helmet in their sect's colour, Fertiliser I boots and a wooden Sharpness X + Nature's Wrath sword, none of it dropped
// (their drops: loot_table/entities/natures_followers_<sect>). Burning arrows and Fire Aspect hits do 2x damage to them (LivingEntityMixin);
// their boots fertilise like a player's; hitting them sounds like breaking leaves; each wears its sect's fruit (an item display riding it)
// over its helmet. 1% drop their sect's helmet: a player wearing it gets the same fruit over their head and its effects for as long
// as it's on (infinite + ambient, which marks them as the helmet's). The Apple Helmet also halves hunger (PlayerEntityMixin).
public class NaturesFollowers {

    private static final String EQUIPPED_TAG = "natures_followers_equipped";
    public static final RegistryKey<Enchantment> NATURES_WRATH = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("natures_wrath"));
    private static final int MOSS = 0x596E2D;
    private static final int GLOWING_TICKS = 100;
    private static final float FIRE_MULTIPLIER = 2.0F;
    public static final String CROWN_TAG = "natures_followers_crown";
    private static final float CROWN_SIZE = 0.5F, CROWN_LIFT = 0.3F, PLAYER_CROWN_LIFT = 0.6F; // a player carries riders lower down
    private static final float APPLE_HUNGER = 0.5F;

    private static final LoadedEntities<ZombieEntity> ZOMBIES = LoadedEntities.of(ZombieEntity.class);
    private static final LoadedEntities<DisplayEntity.ItemDisplayEntity> DISPLAYS = LoadedEntities.of(DisplayEntity.ItemDisplayEntity.class);

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof ZombieEntity zombie && isFollower(zombie) && zombie.addCommandTag(EQUIPPED_TAG)) {
                equip(zombie, world, FollowerSect.of(zombie));
            }
        });
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            for (ZombieEntity zombie : ZOMBIES.in(world)) {
                if (!isFollower(zombie)) {
                    continue;
                }
                Fertiliser.tick(zombie); // their Fertiliser boots work like a player's
                if (zombie.isAlive() && zombie.getPassengerList().isEmpty()) {
                    crown(world, zombie, FollowerSect.of(zombie));
                }
            }
            for (ServerPlayerEntity player : world.getPlayers()) {
                helmet(world, player);
            }
            // a crown left behind (its zombie or player died, was removed or converted) goes too
            DISPLAYS.in(world).stream().filter(display -> display.getCommandTags().contains(CROWN_TAG) && !display.hasVehicle()).forEach(Entity::discard);
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (!blocked && entity instanceof PlayerEntity && source.getAttacker() instanceof ZombieEntity zombie && FollowerSect.of(zombie) == FollowerSect.GLOW_BERRY) {
                entity.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, GLOWING_TICKS), zombie);
            }
            if (isFollower(entity) && source.getAttacker() instanceof PlayerEntity) {
                entity.getWorld().playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.BLOCK_AZALEA_LEAVES_BREAK, SoundCategory.HOSTILE,
                        1.0F, 0.8F + entity.getRandom().nextFloat() * 0.4F);
            }
        });
    }

    // A player's sect helmet: the crown and its effects while worn, both gone once it's off.
    private static void helmet(ServerWorld world, ServerPlayerEntity player) {
        FollowerSect worn = player.isAlive() && !player.isSpectator() ? FollowerSect.worn(player) : null;
        List<Entity> crowns = player.getPassengerList().stream().filter(passenger -> passenger.getCommandTags().contains(CROWN_TAG)).toList();
        crowns.stream().filter(crown -> worn == null || !crown.getCommandTags().contains(worn.crownTag())).forEach(Entity::discard);
        if (worn != null && crowns.stream().noneMatch(crown -> crown.getCommandTags().contains(worn.crownTag()))) {
            crown(world, player, worn);
        }
        for (FollowerSect sect : FollowerSect.values()) {
            for (RegistryEntry<StatusEffect> type : sect.helmetEffects) {
                StatusEffectInstance effect = player.getStatusEffect(type);
                if (sect == worn && effect == null) {
                    player.addStatusEffect(new StatusEffectInstance(type, StatusEffectInstance.INFINITE, 0, true, false, true));
                } else if (sect != worn && effect != null && effect.isInfinite() && effect.isAmbient()) {
                    player.removeStatusEffect(type);
                }
            }
        }
    }

    public static float exhaustion(PlayerEntity player, float exhaustion) {
        return FollowerSect.worn(player) == FollowerSect.APPLE ? exhaustion * APPLE_HUNGER : exhaustion;
    }

    // The sect's fruit riding on the head, just above the helmet; it faces whoever looks at it.
    private static void crown(ServerWorld world, LivingEntity wearer, FollowerSect sect) {
        DisplayEntity.ItemDisplayEntity display = new DisplayEntity.ItemDisplayEntity(EntityType.ITEM_DISPLAY, world);
        display.setItemStack(new ItemStack(sect.crown));
        display.setTransformation(new AffineTransformation(new Vector3f(0, wearer instanceof PlayerEntity ? PLAYER_CROWN_LIFT : CROWN_LIFT, 0), null, new Vector3f(CROWN_SIZE, CROWN_SIZE, CROWN_SIZE), null));
        display.setBillboardMode(DisplayEntity.BillboardMode.VERTICAL);
        if (sect.glows) {
            display.setBrightness(new Brightness(15, 15));
        }
        display.addCommandTag(CROWN_TAG);
        display.addCommandTag(sect.crownTag());
        display.refreshPositionAndAngles(wearer.getX(), wearer.getY() + wearer.getHeight(), wearer.getZ(), 0, 0);
        world.spawnEntity(display);
        display.startRiding(wearer, true);
    }

    public static boolean isFollower(Entity entity) {
        return FollowerSect.of(entity) != null;
    }

    private static void equip(ZombieEntity zombie, ServerWorld world, FollowerSect sect) {
        Registry<Enchantment> enchantments = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        ItemStack boots = leather(Items.LEATHER_BOOTS, MOSS);
        boots.addEnchantment(enchantments.getOrThrow(Fertiliser.KEY), 1);
        ItemStack sword = new ItemStack(UniqueWeapons.NATURES_SWORD);
        sword.addEnchantment(enchantments.getOrThrow(Enchantments.SHARPNESS), 10);
        sword.addEnchantment(enchantments.getOrThrow(NATURES_WRATH), 1);
        zombie.setBaby(false);
        zombie.equipStack(EquipmentSlot.HEAD, leather(Items.LEATHER_HELMET, sect.helmetColour));
        zombie.equipStack(EquipmentSlot.CHEST, leather(Items.LEATHER_CHESTPLATE, MOSS));
        zombie.equipStack(EquipmentSlot.LEGS, leather(Items.LEATHER_LEGGINGS, MOSS));
        zombie.equipStack(EquipmentSlot.FEET, boots);
        zombie.equipStack(EquipmentSlot.MAINHAND, sword);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            zombie.setEquipmentDropChance(slot, 0.0F);
        }
        zombie.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(sect.health);
        EntityAttributeInstance speed = zombie.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        speed.setBaseValue(speed.getBaseValue() * sect.speed);
        zombie.setHealth(zombie.getMaxHealth());
        zombie.setPersistent();
    }

    private static ItemStack leather(Item item, int colour) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(colour));
        return stack;
    }

    // Burning arrows (Flame) and Fire Aspect melee hits do double damage to them; a sect's own hits are scaled here so Sharpness counts too.
    public static float damage(LivingEntity target, DamageSource source, float amount) {
        FollowerSect attacker = source.getAttacker() == null || source.getSource() != source.getAttacker() ? null : FollowerSect.of(source.getAttacker());
        if (attacker != null) {
            amount *= attacker.damage;
        }
        if (!isFollower(target)) {
            return amount;
        }
        boolean burningArrow = source.getSource() instanceof PersistentProjectileEntity arrow && arrow.isOnFire();
        ItemStack weapon = source.getWeaponStack();
        boolean fireAspect = source.getSource() == source.getAttacker() && weapon != null && EnchantLevels.level(weapon, Enchantments.FIRE_ASPECT) > 0;
        return burningArrow || fireAspect ? amount * FIRE_MULTIPLIER : amount;
    }
}
