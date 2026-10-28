package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.scout.RevengeRaids;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.Difficulty;

// Alexnoseder's / Illusioner's Revenge: like Bad Omen. A player who has it and walks into a village starts that kind of
// revenge raid there (RevengeRaids) and the effect is used up.
public class RevengeEffect extends StatusEffect {

    private static final int CHECK_INTERVAL = 20; // village check once a second

    private final RevengeRaids.Kind kind;

    public RevengeEffect(RevengeRaids.Kind kind, int colour) {
        super(StatusEffectCategory.HARMFUL, colour);
        this.kind = kind;
    }

    @Override
    public boolean canApplyUpdateEffect(int duration, int amplifier) {
        return duration % CHECK_INTERVAL == 0;
    }

    // Returning false removes the effect (as Bad Omen does when its raid begins).
    @Override
    public boolean applyUpdateEffect(ServerWorld world, LivingEntity entity, int amplifier) {
        return !(entity instanceof ServerPlayerEntity player) || player.isSpectator() || world.getDifficulty() == Difficulty.PEACEFUL
                || !world.isNearOccupiedPointOfInterest(player.getBlockPos()) || !RevengeRaids.start(world, player.getBlockPos(), kind);
    }
}
