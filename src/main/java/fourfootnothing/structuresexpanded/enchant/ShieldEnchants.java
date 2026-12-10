package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.effect.EnchantmentEffectTarget;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.BoggedEntity;
import net.minecraft.entity.mob.WitchEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

// Hits a shield blocks (LivingEntityMixin; melee only, same as a shield's vanilla knockback). A blocked hit never reaches post_attack,
// so a shield's Thorns (vanilla's chance and damage, tag structuresexpanded:thorns_items) is run from here.
// Poison (shields, I; data/structuresexpanded/enchantment/poison.json): a player's block gives the attacker 3 s of Poison III, then
// 10 s cooldown. Undead take it too (vanilla makes them immune: canPoison lets this poison through, LivingEntityMixin); bosses don't. Book: witches 2%, bogged 1%, player kills only.
// The damage that poison does counts for the blocker's Am I A Pufferfish? (ProgressAdvancements).
public class ShieldEnchants {

    public static final RegistryKey<Enchantment> POISON = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("poison"));
    private static final int POISON_TICKS = 60, POISON_AMPLIFIER = 2, POISON_COOLDOWN = 200;
    private static final float WITCH_CHANCE = 0.02F, BOGGED_CHANCE = 0.01F;
    private record Poisoner(UUID player, long until) {
    }

    private static final Map<LivingEntity, Poisoner> POISONED = new WeakHashMap<>(); // attacker -> who poisoned it, until when
    private static final Map<LivingEntity, Long> POISON_READY = new WeakHashMap<>(); // blocker -> game time Poison works again. shortcut: per player, not per shield, store it on the stack if shields should cool down apart

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            Poisoner poisoner = source.isOf(DamageTypes.MAGIC) ? POISONED.get(entity) : null;
            if (poisoner != null && entity.getWorld() instanceof ServerWorld world && world.getTime() <= poisoner.until()
                    && world.getServer().getPlayerManager().getPlayer(poisoner.player()) instanceof ServerPlayerEntity player) {
                ProgressAdvancements.shieldPoison(player, damage);
            }
        });
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            Object mob = context.get(LootContextParameters.THIS_ENTITY);
            float chance = mob instanceof WitchEntity ? WITCH_CHANCE : mob instanceof BoggedEntity ? BOGGED_CHANCE : 0;
            if (context.get(LootContextParameters.ATTACKING_ENTITY) instanceof PlayerEntity && LootingDrops.roll(context, chance)) {
                drops.add(LevelFiveBooks.book(context.getWorld().getRegistryManager(), POISON, 1));
            }
        });
    }

    public static void blocked(ServerWorld world, LivingEntity blocker, ItemStack shield, DamageSource source) {
        // thorns coming back from a shield doesn't count as a hit, or two blocking players would bounce it between them
        if (source.isIn(DamageTypeTags.IS_PROJECTILE) || source.isOf(DamageTypes.THORNS) || !(source.getSource() instanceof LivingEntity attacker)) {
            return;
        }
        EnchantmentHelper.forEachEnchantment(shield, LivingEntity.getSlotForHand(blocker.getActiveHand()), blocker, (enchantment, level, context) ->
                enchantment.value().onTargetDamaged(world, level, context, EnchantmentEffectTarget.VICTIM, blocker, source));
        if (blocker instanceof PlayerEntity && EnchantLevels.level(shield, POISON) > 0 && world.getTime() >= POISON_READY.getOrDefault(blocker, 0L)) {
            Poisoner before = POISONED.put(attacker, new Poisoner(blocker.getUuid(), world.getTime() + POISON_TICKS)); // first: canPoison reads it
            if (attacker.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, POISON_TICKS, POISON_AMPLIFIER), blocker)) {
                POISON_READY.put(blocker, world.getTime() + POISON_COOLDOWN);
            } else if (before == null) {
                POISONED.remove(attacker);
            } else {
                POISONED.put(attacker, before);
            }
        }
    }

    // A shield's poison is going on this entity: it takes Poison even if it's undead (LivingEntityMixin.canHaveStatusEffect).
    public static boolean canPoison(LivingEntity entity) {
        Poisoner poisoner = POISONED.get(entity);
        return poisoner != null && entity.getWorld().getTime() <= poisoner.until();
    }
}
