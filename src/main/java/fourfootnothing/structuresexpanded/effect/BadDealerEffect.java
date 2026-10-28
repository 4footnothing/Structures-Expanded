package fourfootnothing.structuresexpanded.effect;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;

// Bad Dealer: no villager or wandering trader will trade (BadDealer). Lancaster's dying curse.
public class BadDealerEffect extends StatusEffect {

    public static final int COLOUR = 0x2546A6; // lapis blue

    public BadDealerEffect() {
        super(StatusEffectCategory.HARMFUL, COLOUR);
    }
}
