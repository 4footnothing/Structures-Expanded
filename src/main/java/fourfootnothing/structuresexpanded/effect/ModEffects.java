package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.scout.RevengeRaids;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

// Status effects: Degradation (copper temple debuffs), Copper Cure (protects gear from Degradation), the two scout party Revenges
// Freeze (the Illusioner's Pupil, Frozen), Heated Up (HeatedUp), Negotiator (Negotiator), Bad Dealer (BadDealer), Nature's Wrath, Rower, Support (enchant/Support), Insomniac and Golden Touch (GoldenTouch).
public class ModEffects {

    public static final RegistryEntry<StatusEffect> DEGRADATION = register("degradation", new DegradationEffect());
    public static final RegistryEntry<StatusEffect> COPPER_CURE = register("copper_cure", new CopperCureEffect());
    public static final RegistryEntry<StatusEffect> ALEXNOSEDERS_REVENGE = register("alexnoseders_revenge", new RevengeEffect(RevengeRaids.Kind.ALEXNOSEDER, 0x8B1A1A));
    public static final RegistryEntry<StatusEffect> ILLUSIONERS_REVENGE = register("illusioners_revenge", new RevengeEffect(RevengeRaids.Kind.ILLUSIONER, 0x2B4C9E));
    public static final RegistryEntry<StatusEffect> FREEZE = register("freeze", new FreezeEffect());
    public static final RegistryEntry<StatusEffect> ICE_WALKER = register("ice_walker", new IceWalkerEffect());
    public static final RegistryEntry<StatusEffect> HEATED_UP = register("heated_up", new HeatedUpEffect());
    public static final RegistryEntry<StatusEffect> NEGOTIATOR = register("negotiator", new NegotiatorEffect());
    public static final RegistryEntry<StatusEffect> BAD_DEALER = register("bad_dealer", new BadDealerEffect());
    public static final RegistryEntry<StatusEffect> NATURES_WRATH = register("natures_wrath", new NaturesWrathEffect());
    public static final RegistryEntry<StatusEffect> ROWER = register("rower", new RowerEffect());
    public static final RegistryEntry<StatusEffect> SUPPORT = register("support", new SupportEffect());
    public static final RegistryEntry<StatusEffect> INSOMNIAC = register("insomniac", new InsomniacEffect());
    public static final RegistryEntry<StatusEffect> GOLDEN_TOUCH = register("golden_touch", new GoldenTouchEffect());
    public static final float ROWER_SPEED = 1.5F, ROWER_SPEED_2 = 5F; // Rower, Rower II

    public static void register() {
        // loads the class (effects register in the static fields above)
    }

    private static RegistryEntry<StatusEffect> register(String name, StatusEffect effect) {
        return Registry.registerReference(Registries.STATUS_EFFECT, Identifier.of("structuresexpanded", name), effect);
    }
}
