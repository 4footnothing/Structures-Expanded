package fourfootnothing.structuresexpanded.effect;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;

// Insomniac: no phantoms spawn on you (PhantomSpawnerMixin). From eating an Insomniac (item/Insomniac), lasts until death (milk-proof).
public class InsomniacEffect extends StatusEffect {

    public static final int COLOUR = 0x5C6B9E; // phantom blue

    public InsomniacEffect() {
        super(StatusEffectCategory.BENEFICIAL, COLOUR);
    }
}
