package fourfootnothing.structuresexpanded.boss.slimeking;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossTimers;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Every 24 s of his fight the true Slime King enrages every slime within 10 blocks (not his guard): 30% faster and 20% more damage, for good.
final class SlimeKingEnrage {

    private static final int INTERVAL = 480;
    private static final double RADIUS = 10, SPEED = 0.3, DAMAGE = 0.2;
    private static final Identifier SPEED_ID = Structuresexpanded.id("slime_king_enrage_speed"), DAMAGE_ID = Structuresexpanded.id("slime_king_enrage_damage");
    private static final Map<UUID, Integer> TIMERS = new HashMap<>(); // king -> ticks to the next one

    private SlimeKingEnrage() {
    }

    static void tick(SlimeEntity king, ServerWorld world, boolean fighting) {
        if (!fighting) {
            return;
        }
        int left = TIMERS.getOrDefault(king.getUuid(), INTERVAL) - 1; // the first 24 s into the fight
        TIMERS.put(king.getUuid(), left > 0 ? left : INTERVAL);
        if (left > 0) {
            return;
        }
        for (SlimeEntity slime : world.getEntitiesByClass(SlimeEntity.class, king.getBoundingBox().expand(RADIUS),
                slime -> slime.getType() == EntityType.SLIME && slime != king && !SlimeKingBoss.isGuard(slime) && slime.squaredDistanceTo(king) <= RADIUS * RADIUS)) {
            boost(slime, EntityAttributes.MOVEMENT_SPEED, SPEED_ID, SPEED);
            boost(slime, EntityAttributes.ATTACK_DAMAGE, DAMAGE_ID, DAMAGE);
            CoppercaDisplays.particle(world, ParticleTypes.ANGRY_VILLAGER, slime.getX(), slime.getY() + slime.getHeight() + 0.3, slime.getZ(), 3, 0.3, 0.2, 0.3, 0);
        }
        CoppercaDisplays.particle(world, ParticleTypes.ANGRY_VILLAGER, king.getX(), king.getY() + 0.6, king.getZ(), 8, 0.4, 0.3, 0.4, 0);
        CoppercaDisplays.playSound(world, king.getPos(), "entity.ravager.roar", 1.5F, 1.9F); // a squeaky roar
    }

    private static void boost(SlimeEntity slime, RegistryEntry<EntityAttribute> attribute, Identifier id, double amount) {
        EntityAttributeInstance instance = slime.getAttributeInstance(attribute);
        if (instance != null) {
            instance.overwritePersistentModifier(new EntityAttributeModifier(id, amount, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    // Debug overlay.
    static String timers(MobEntity king) {
        Integer left = TIMERS.get(king.getUuid());
        return BossTimers.of("enrage", left == null ? INTERVAL : left);
    }

    static void end(UUID king) {
        TIMERS.remove(king);
    }

    static void clear() {
        TIMERS.clear();
    }
}
