package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.block.Block;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.TintedParticleEffect;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;

// Nature's Wrath (3 s per hit from a Nature's Wrath sword, enchantment/natures_wrath.json): only while standing on nature
// (#structuresexpanded:natures_wrath_ground: grass, moss, leaves..., not wood) it hurts like Poison (1 every 25 ticks, never below
// 1 health) and gives Slowness I, with a vine grabbing at their feet (NaturesWrathVines). Leaf particles. Heated Up ends it and keeps
// it off (LivingEntityMixin).
public class NaturesWrathEffect extends StatusEffect {

    public static final int COLOUR = 0x4F7A28; // leaf green
    private static final TagKey<Block> GROUND = TagKey.of(RegistryKeys.BLOCK, Structuresexpanded.id("natures_wrath_ground"));
    private static final int DAMAGE_INTERVAL = 25; // Poison I
    private static final int SLOWNESS_TICKS = 20;  // topped up while on nature, so it wears off soon after stepping off

    public NaturesWrathEffect() {
        super(StatusEffectCategory.HARMFUL, COLOUR, TintedParticleEffect.create(ParticleTypes.TINTED_LEAVES, 0xFF000000 | COLOUR));
    }

    @Override
    public boolean canApplyUpdateEffect(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyUpdateEffect(ServerWorld world, LivingEntity entity, int amplifier) {
        if (HeatedUp.isHeatedUp(entity)) {
            return false; // removed
        }
        if (!entity.isOnGround() || !world.getBlockState(entity.getSteppingPos()).isIn(GROUND)) {
            return true;
        }
        NaturesWrathVines.grab(world, entity);
        StatusEffectInstance slowness = entity.getStatusEffect(StatusEffects.SLOWNESS);
        if (slowness == null || slowness.getDuration() < SLOWNESS_TICKS / 2) {
            entity.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, SLOWNESS_TICKS, 0, false, false, true));
        }
        if (entity.age % DAMAGE_INTERVAL == 0 && entity.getHealth() > 1.0F) {
            entity.damage(world, world.getDamageSources().magic(), 1.0F);
        }
        return true;
    }
}
