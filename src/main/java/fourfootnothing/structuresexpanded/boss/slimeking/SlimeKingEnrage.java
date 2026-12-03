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
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Every 24 s of his fight the true Slime King enrages every slime within 10 blocks (not his guard) for 10 s: 30% faster, 20% more damage,
// glowing green sparks all the while. Temporary modifiers (never saved): an unloaded slime calms down.
final class SlimeKingEnrage {

    private static final int INTERVAL = 480, DURATION = 200, SPARK_EVERY = 4;
    private static final double RADIUS = 10, SPEED = 0.3, DAMAGE = 0.2;
    private static final Identifier SPEED_ID = Structuresexpanded.id("slime_king_enrage_speed"), DAMAGE_ID = Structuresexpanded.id("slime_king_enrage_damage");
    private static final DustParticleEffect SPARK = new DustParticleEffect(0x55FF33, 1.3F);
    private static final Map<UUID, Integer> TIMERS = new HashMap<>(); // king -> ticks to the next one
    private static final Map<UUID, Enraged> ENRAGED = new HashMap<>(); // slime -> its world and when it calms down

    private record Enraged(ServerWorld world, long until) {
    }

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
            ENRAGED.put(slime.getUuid(), new Enraged(world, world.getTime() + DURATION));
            CoppercaDisplays.particle(world, ParticleTypes.ANGRY_VILLAGER, slime.getX(), slime.getY() + slime.getHeight() + 0.3, slime.getZ(), 3, 0.3, 0.2, 0.3, 0);
        }
        CoppercaDisplays.particle(world, SPARK, king.getX(), king.getY() + 0.5, king.getZ(), 60, RADIUS / 3, 0.4, RADIUS / 3, 0);
        CoppercaDisplays.particle(world, ParticleTypes.ANGRY_VILLAGER, king.getX(), king.getY() + 0.6, king.getZ(), 8, 0.4, 0.3, 0.4, 0);
        CoppercaDisplays.playSound(world, king.getPos(), "entity.ravager.roar", 1.5F, 1.9F); // a squeaky roar
    }

    // Every tick (SlimeKingBoss.tickWorld): sparks round the enraged ones, calming down when their 10 s are up.
    static void tickWorld(ServerWorld world) {
        boolean spark = world.getTime() % SPARK_EVERY == 0;
        ENRAGED.entrySet().removeIf(entry -> {
            if (entry.getValue().world() != world) {
                return false;
            }
            if (!(world.getEntity(entry.getKey()) instanceof SlimeEntity slime) || !slime.isAlive()) {
                return true; // dead or unloaded (its modifiers weren't saved)
            }
            if (world.getTime() >= entry.getValue().until()) {
                calm(slime);
                return true;
            }
            if (spark) {
                double size = slime.getWidth() * 0.4;
                CoppercaDisplays.particle(world, SPARK, slime.getX(), slime.getY() + slime.getHeight() * 0.5, slime.getZ(), 3, size, slime.getHeight() * 0.4, size, 0);
                CoppercaDisplays.particle(world, ParticleTypes.HAPPY_VILLAGER, slime.getX(), slime.getY() + slime.getHeight() * 0.5, slime.getZ(), 1, size, slime.getHeight() * 0.4, size, 0);
            }
            return false;
        });
    }

    private static void boost(SlimeEntity slime, RegistryEntry<EntityAttribute> attribute, Identifier id, double amount) {
        EntityAttributeInstance instance = slime.getAttributeInstance(attribute);
        if (instance != null) {
            instance.removeModifier(id);
            if (amount != 0) { // 0: calmed down
                instance.addTemporaryModifier(new EntityAttributeModifier(id, amount, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        }
    }

    private static void calm(SlimeEntity slime) {
        boost(slime, EntityAttributes.MOVEMENT_SPEED, SPEED_ID, 0);
        boost(slime, EntityAttributes.ATTACK_DAMAGE, DAMAGE_ID, 0);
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
        ENRAGED.clear();
    }
}
