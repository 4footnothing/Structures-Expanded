package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.item.v1.EnchantmentEvents;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;

import java.util.List;

// The Slime King's crown: he and his guard wear one (head slot, drawn on slimes by client/render/SlimeCrownFeature), his drops add one
// (StructureBossDrops). On a player's head (a 3D crown, items/slime_crown.json): +1 armour, 210 durability, only Mending / Unbreaking;
// slimes leave the wearer alone unless the wearer hit them (MobEntityMixin, SlimeEntityMixin), and others' projectiles heal 1 HP instead of hurting (EntityMixin).
public final class SlimeCrown {

    private static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("slime_crown"));
    public static final Item ITEM = new Item(new Item.Settings().registryKey(KEY).maxDamage(210).rarity(Rarity.EPIC).enchantable(15)
            .component(DataComponentTypes.EQUIPPABLE, EquippableComponent.builder(EquipmentSlot.HEAD).build())
            .attributeModifiers(AttributeModifiersComponent.builder().add(EntityAttributes.ARMOR,
                    new EntityAttributeModifier(Structuresexpanded.id("slime_crown"), 1, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.HEAD).build())
            .component(DataComponentTypes.LORE, new LoreComponent(List.of(line("Worn by the Slime King and his guard.", Formatting.DARK_PURPLE),
                    line("Slimes no longer fight you.", Formatting.GOLD), line("Projectiles do no harm and heal you +1 HP.", Formatting.GOLD)))));
    private static final float HEAL = 1;
    private static final int DEFLECT_COST = 1, HEAL_COST = 3; // durability per caught projectile: 3 when it heals, 1 at full health

    private SlimeCrown() {
    }

    private static Text line(String text, Formatting color) {
        return Text.literal(text).styled(style -> style.withItalic(false).withColor(color));
    }

    public static void register() {
        Registry.register(Registries.ITEM, KEY, ITEM);
        EnchantmentEvents.ALLOW_ENCHANTING.register((enchantment, target, context) -> target.isOf(ITEM)
                && !enchantment.matchesKey(Enchantments.MENDING) && !enchantment.matchesKey(Enchantments.UNBREAKING) ? TriState.FALSE : TriState.DEFAULT);
    }

    // On the boss's head (never dropped: his drops give the crown).
    public static void wear(MobEntity mob) {
        if (!mob.getEquippedStack(EquipmentSlot.HEAD).isOf(ITEM)) {
            mob.equipStack(EquipmentSlot.HEAD, new ItemStack(ITEM));
            mob.setEquipmentDropChance(EquipmentSlot.HEAD, 0);
        }
    }

    public static boolean worn(Entity entity) {
        return entity instanceof PlayerEntity player && player.getEquippedStack(EquipmentSlot.HEAD).isOf(ITEM);
    }

    // A slime (not a magma cube) leaves a crowned player alone, unless that player hit it.
    public static boolean spares(MobEntity mob, LivingEntity target) {
        return mob.getType() == EntityType.SLIME && worn(target) && mob.getAttacker() != target;
    }

    // Someone else's projectile hitting a crowned player: gone, and a heal instead of harm.
    public static boolean absorbs(Entity hit, ProjectileEntity projectile) {
        return worn(hit) && projectile.getOwner() != hit;
    }

    public static void absorb(ServerWorld world, PlayerEntity player, ProjectileEntity projectile) {
        projectile.discard();
        boolean heals = player.getHealth() < player.getMaxHealth();
        player.getEquippedStack(EquipmentSlot.HEAD).damage(heals ? HEAL_COST : DEFLECT_COST, player, EquipmentSlot.HEAD);
        CoppercaDisplays.playSound(world, player.getPos(), "minecraft:entity.slime.squish_small", 0.8F, 1.2F);
        if (heals) {
            player.heal(HEAL);
            world.spawnParticles(ParticleTypes.HEART, player.getX(), player.getBodyY(1.0), player.getZ(), 1, 0.2, 0.2, 0.2, 0);
        }
    }
}
