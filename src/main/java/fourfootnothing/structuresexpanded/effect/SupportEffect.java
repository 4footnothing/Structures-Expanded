package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.server.world.ServerWorld;

// Support (enchant/Support): 1 golden heart, back every 30 s if lost, heals like Regeneration I, and 10% less damage (Support.damage).
// Heals here because vanilla Regeneration times itself by its remaining duration.
public class SupportEffect extends StatusEffect {

    public static final int COLOUR = 0xFFC83D; // gold
    private static final float HEART = 2;
    private static final int HEAL_INTERVAL = 50, HEART_INTERVAL = 600;

    public SupportEffect() {
        super(StatusEffectCategory.BENEFICIAL, COLOUR);
        addAttributeModifier(EntityAttributes.MAX_ABSORPTION, Structuresexpanded.id("effect.support"), HEART, EntityAttributeModifier.Operation.ADD_VALUE);
    }

    @Override
    public boolean canApplyUpdateEffect(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyUpdateEffect(ServerWorld world, LivingEntity entity, int amplifier) {
        if (entity.age % HEAL_INTERVAL == 0) {
            entity.heal(1);
        }
        if (entity.age % HEART_INTERVAL == 0) {
            giveHeart(entity);
        }
        return true;
    }

    @Override
    public void onApplied(LivingEntity entity, int amplifier) {
        super.onApplied(entity, amplifier);
        giveHeart(entity);
    }

    private static void giveHeart(LivingEntity entity) {
        entity.setAbsorptionAmount(Math.max(entity.getAbsorptionAmount(), HEART));
    }
}
