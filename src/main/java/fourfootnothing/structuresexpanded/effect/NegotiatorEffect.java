package fourfootnothing.structuresexpanded.effect;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;

// Negotiator: villager trades 25% cheaper, an emerald shimmer and green sparkles (Negotiator).
public class NegotiatorEffect extends StatusEffect {

    public static final int COLOUR = 0x17DD62; // emerald green

    public NegotiatorEffect() {
        super(StatusEffectCategory.BENEFICIAL, COLOUR);
    }
}
