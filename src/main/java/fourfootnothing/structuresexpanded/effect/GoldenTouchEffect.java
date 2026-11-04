package fourfootnothing.structuresexpanded.effect;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;

// Golden Touch: armour and tools turn golden while it lasts (GoldenTouch). From mining mobs' hits and the Golden Touch potion.
public class GoldenTouchEffect extends StatusEffect {

    public static final int COLOUR = 0xF9D849; // gold

    public GoldenTouchEffect() {
        super(StatusEffectCategory.NEUTRAL, COLOUR);
    }
}
