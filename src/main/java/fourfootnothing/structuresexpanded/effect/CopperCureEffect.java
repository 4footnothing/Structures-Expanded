package fourfootnothing.structuresexpanded.effect;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;

// Copper Cure: Degradation can't wear down armour, tools or shields, which get a copper shimmer (mining is still slowed).
public class CopperCureEffect extends StatusEffect {

    public static final int COLOUR = 0xE77C56; // copper ingot orange

    public CopperCureEffect() {
        super(StatusEffectCategory.BENEFICIAL, COLOUR);
    }
}
