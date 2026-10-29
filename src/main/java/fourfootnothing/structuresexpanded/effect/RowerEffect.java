package fourfootnothing.structuresexpanded.effect;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;

// Rower: boats it drives go 1.5x as fast (AbstractBoatEntityMixin). Comes from the Rower potion, lasts until death (milk-proof).
public class RowerEffect extends StatusEffect {

    public static final int COLOUR = 0x3F76E4; // water blue

    public RowerEffect() {
        super(StatusEffectCategory.BENEFICIAL, COLOUR);
    }
}
