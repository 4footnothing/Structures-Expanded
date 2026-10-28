package fourfootnothing.structuresexpanded.effect;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;

// Heated Up: no Freeze, no freezing in powder snow, melts snow underfoot, glows like a torch with a flame on the head (HeatedUp).
public class HeatedUpEffect extends StatusEffect {

    public static final int COLOUR = 0xFF7A1C; // flame orange

    public HeatedUpEffect() {
        super(StatusEffectCategory.BENEFICIAL, COLOUR);
    }
}
