package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BlocksAttacksComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// Heavy Blow (swords, I-IV; data/structuresexpanded/enchantment/heavy_blow.json): every 40 / 35 / 25 / 10 hits a player lands with it stun the
// mob: Slowness III (-45%, the nearest to half speed) and Weakness I for 2 s, and a shield blocking that hit is disabled like an axe's.
// Books: crafted I (Sword for Hire), II-IV from Squire, Knight, Unnoble Knight (rewards), higher levels on an anvil once unlocked (UnlockedLevels).
public class HeavyBlow {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("heavy_blow"));
    private static final int[] HITS_PER_STUN = {0, 40, 35, 25, 10};
    private static final int TICKS = 40;
    private static final float SHIELD_SECONDS = 5; // an axe's
    // shortcut: counted per player in memory (a count on the sword would replay its equip animation every hit), lost on restart; save it as a player attachment if a lost count gets noticed
    private static final Map<UUID, Integer> HITS = new ConcurrentHashMap<>();

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) -> {
            if (source.isOf(DamageTypes.PLAYER_ATTACK) && source.getAttacker() instanceof PlayerEntity player && entity.getWorld() instanceof ServerWorld world) {
                hit(world, player, player.getMainHandStack(), entity, blocked);
            }
        });
    }

    private static void hit(ServerWorld world, PlayerEntity player, ItemStack sword, LivingEntity target, boolean blocked) {
        int level = Math.min(HITS_PER_STUN.length - 1, EnchantLevels.level(sword, KEY));
        if (level == 0 || !sword.isIn(ItemTags.SWORDS)) {
            return;
        }
        int hits = HITS.merge(player.getUuid(), 1, Integer::sum);
        if (hits < HITS_PER_STUN[level]) {
            return;
        }
        HITS.remove(player.getUuid());
        ItemStack shield = target.getBlockingItem();
        BlocksAttacksComponent blocks = shield == null ? null : shield.get(DataComponentTypes.BLOCKS_ATTACKS);
        if (blocked && blocks != null) {
            blocks.applyShieldCooldown(world, target, SHIELD_SECONDS, shield);
        }
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, TICKS, 2), player);
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, TICKS, 0), player);
        world.playSound(null, target.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, SoundCategory.PLAYERS, 1F, 0.6F);
    }
}
