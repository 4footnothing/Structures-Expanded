package fourfootnothing.structuresexpanded.boss.illagercamp;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

// Alexnoseder's war horn (below half health, every 20s): every pillager/illager within 15 blocks gets
// Strength I + Speed II for 10s and goes for the nearest player.
public class AlexnosederHorn {

    private static final double RANGE = 15;
    private static final double TARGET_RANGE = 32;
    private static final int EFFECT_TICKS = 200;

    static void call(MobEntity alex, ServerWorld world) {
        CoppercaDisplays.playSound(world, alex.getPos(), "minecraft:event.raid.horn", 4.0F, 1.0F); // volume > 1 = heard further
        CoppercaDisplays.particle(world, ParticleTypes.ANGRY_VILLAGER, alex.getX(), alex.getBodyY(1.1), alex.getZ(), 5, 0.4, 0.2, 0.4, 0);
        for (RaiderEntity raider : world.getEntitiesByClass(RaiderEntity.class, alex.getBoundingBox().expand(RANGE),
                raider -> raider != alex && raider.isAlive() && !StructureBosses.isStructureBoss(raider) && raider.squaredDistanceTo(alex) <= RANGE * RANGE)) {
            raider.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, EFFECT_TICKS, 0), alex);
            raider.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, EFFECT_TICKS, 1), alex);
            if (!(raider.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player))) {
                ServerPlayerEntity nearest = StructureBosses.nearestFighter(world, raider.getPos(), TARGET_RANGE);
                if (nearest != null) {
                    raider.setTarget(nearest);
                }
            }
            CoppercaDisplays.particle(world, ParticleTypes.ANGRY_VILLAGER, raider.getX(), raider.getBodyY(1.1), raider.getZ(), 3, 0.3, 0.2, 0.3, 0);
        }
    }
}
