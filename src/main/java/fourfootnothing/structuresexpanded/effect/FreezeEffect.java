package fourfootnothing.structuresexpanded.effect;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.util.Identifier;

// Freeze: can't walk or jump, half damage (LivingEntityMixin). Frozen holds the player in place inside a block of ice and lets another
// player break them out; a mob is held in a block of ice fitted round it, doing nothing.
public class FreezeEffect extends StatusEffect {

    private static final Identifier MODIFIER = Identifier.of("structuresexpanded", "effect.freeze");

    public FreezeEffect() {
        super(StatusEffectCategory.HARMFUL, 0xA5E8FF); // pale ice blue
        addAttributeModifier(EntityAttributes.MOVEMENT_SPEED, MODIFIER, -1.0, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(EntityAttributes.JUMP_STRENGTH, MODIFIER, -1.0, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    @Override
    public boolean canApplyUpdateEffect(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyUpdateEffect(ServerWorld world, LivingEntity entity, int amplifier) {
        if (!(entity instanceof PlayerEntity)) { // players: Frozen's own tick
            Frozen.holdMob(world, entity);
        }
        return true;
    }
}
