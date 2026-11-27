package fourfootnothing.structuresexpanded.backport;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvent;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

// Vanilla 1.21.11's parched: 16 HP, arrows of Weakness (0:30), slower shots than a skeleton, immune to Weakness.
public class ParchedEntity extends AbstractSkeletonEntity {

    public ParchedEntity(EntityType<? extends ParchedEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createParchedAttributes() {
        return AbstractSkeletonEntity.createAbstractSkeletonAttributes().add(EntityAttributes.MAX_HEALTH, 16);
    }

    @Override
    protected PersistentProjectileEntity createArrowProjectile(ItemStack arrow, float damageModifier, @Nullable ItemStack shotFrom) {
        PersistentProjectileEntity projectile = super.createArrowProjectile(arrow, damageModifier, shotFrom);
        if (projectile instanceof ArrowEntity tipped) {
            tipped.addEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 600));
        }
        return projectile;
    }

    @Override
    public boolean canHaveStatusEffect(StatusEffectInstance effect) {
        return effect.getEffectType() != StatusEffects.WEAKNESS && super.canHaveStatusEffect(effect);
    }

    @Override
    protected int getHardAttackInterval() {
        return 50;
    }

    @Override
    protected int getRegularAttackInterval() {
        return 70;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return BackportSounds.PARCHED_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return BackportSounds.PARCHED_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return BackportSounds.PARCHED_DEATH;
    }

    @Override
    public SoundEvent getStepSound() { // public through structuresexpanded.accesswidener
        return BackportSounds.PARCHED_STEP;
    }
}
