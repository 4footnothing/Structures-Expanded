package fourfootnothing.structuresexpanded.boss;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.command.DebugOverlay;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;

// Boss fights scale with the survival players online when they start: +10% max HP and +2% damage each (max +100% / +20%).
// The damage bonus is read back from the HP modifier (LivingEntityMixin), so it's saved with the boss like the HP.
public class BossScaling {

    private static final Identifier HEALTH_ID = Structuresexpanded.id("boss_players");
    private static final double HEALTH_PER_PLAYER = 0.1, MAX_HEALTH_BONUS = 1, DAMAGE_PER_HEALTH = 0.2; // 2% damage per 10% HP

    // A fight starts: rescale to the current player count, keeping its health fraction.
    public static void onFightStart(LivingEntity boss, MinecraftServer server) {
        DebugOverlay.fightStarted(boss);
        EntityAttributeInstance health = boss.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (health == null) {
            return;
        }
        long players = server.getPlayerManager().getPlayerList().stream().filter(CoppercaDisplays::isFighter).count();
        float fraction = boss.getHealth() / boss.getMaxHealth();
        health.overwritePersistentModifier(new EntityAttributeModifier(HEALTH_ID, Math.min(players * HEALTH_PER_PLAYER, MAX_HEALTH_BONUS),
                EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        boss.setHealth(boss.getMaxHealth() * fraction);
    }

    // Everything a scaled boss deals (melee, arrows, scripted attacks: they all name the boss as attacker).
    public static float damage(DamageSource source, float amount) {
        EntityAttributeInstance health = source.getAttacker() instanceof LivingEntity boss ? boss.getAttributeInstance(EntityAttributes.MAX_HEALTH) : null;
        EntityAttributeModifier bonus = health == null ? null : health.getModifier(HEALTH_ID);
        return bonus == null ? amount : amount * (float) (1 + bonus.value() * DAMAGE_PER_HEALTH);
    }
}
