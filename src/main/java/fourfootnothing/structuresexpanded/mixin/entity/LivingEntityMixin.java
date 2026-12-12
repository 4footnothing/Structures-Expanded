package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.BossScaling;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.ArrowTrailEvents;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaMinions;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.golem.GolemBoss;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.boss.withered.WitheredBoss;
import fourfootnothing.structuresexpanded.underground.MiningMobs;
import fourfootnothing.structuresexpanded.effect.HeatedUp;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import fourfootnothing.structuresexpanded.item.SnowPiercer;
import fourfootnothing.structuresexpanded.enchant.Immunity;
import fourfootnothing.structuresexpanded.enchant.Leap;
import fourfootnothing.structuresexpanded.enchant.Resistance;
import fourfootnothing.structuresexpanded.enchant.ThrownAxes;
import fourfootnothing.structuresexpanded.enchant.ShieldEnchants;
import fourfootnothing.structuresexpanded.enchant.Support;
import fourfootnothing.structuresexpanded.naturesfollowers.NaturesFollowers;
import net.minecraft.entity.Entity;
import fourfootnothing.structuresexpanded.shield.MobShields;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    private static final float ROD_DAMAGE_MULTIPLIER = 1.5F;
    // The only effects Copperca can have: the ones his fight gives him.
    private static final Set<RegistryEntry<StatusEffect>> COPPERCA_OWN_EFFECTS = Set.of(StatusEffects.FIRE_RESISTANCE, StatusEffects.INVISIBILITY);

    // Copperca and structure bosses ignore potions: tipped arrows and any other effect (Copperca's own fight effects still apply).
    @Inject(method = "canHaveStatusEffect", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$coppercaIgnoresEffects(StatusEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if ((CoppercaOrbitEvents.isCopperca(entity) && !COPPERCA_OWN_EFFECTS.contains(effect.getEffectType())) || StructureBosses.hasBossImmunities(entity)) {
            cir.setReturnValue(false);
        }
    }

    // A Poison shield's poison reaches undead too (vanilla's ignores_poison_and_regen tag). Bosses stay immune.
    @Inject(method = "canHaveStatusEffect", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$shieldPoison(StatusEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (effect.getEffectType() == StatusEffects.POISON && !entity.getWorld().isClient() && ShieldEnchants.canPoison(entity)
                && !StructureBosses.hasBossImmunities(entity) && !CoppercaOrbitEvents.isCopperca(entity)) {
            cir.setReturnValue(true);
        }
    }

    // Heated Up: Freeze and Nature's Wrath can't take hold. Bosses (ours and vanilla's) are never frozen.
    @Inject(method = "canHaveStatusEffect", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$heatedUpNoFreeze(StatusEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if ((effect.getEffectType() == ModEffects.FREEZE || effect.getEffectType() == ModEffects.NATURES_WRATH) && HeatedUp.isHeatedUp(entity)
                || effect.getEffectType() == ModEffects.FREEZE && SnowPiercer.isBoss(entity)) {
            cir.setReturnValue(false);
        }
    }

    // A shield mob's shield is knocked down by an axe like a player's (MobShields).
    @Inject(method = "takeShieldHit", at = @At("TAIL"))
    private void structuresexpanded$mobShieldHit(ServerWorld world, LivingEntity attacker, CallbackInfo ci) {
        MobShields.shieldHit(world, (LivingEntity) (Object) this, attacker);
    }

    // Bosses never go through a portal (it would take them out of their fight and structure).
    @Inject(method = "canUsePortals", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$noBossPortals(boolean allowVehicles, CallbackInfoReturnable<Boolean> cir) {
        if (StructureBosses.isAnyBoss((LivingEntity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    // Heated Up: powder snow never freezes them.
    @Inject(method = "canFreeze", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$heatedUpNoFreezing(CallbackInfoReturnable<Boolean> cir) {
        if (HeatedUp.isHeatedUp((LivingEntity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    // Bad Dealer, the two Revenges, Rower, Insomniac and never-ending Speed (Everlasting Swiftness) survive milk (and /effect clear without a type):
    // kept aside here, put back below.
    @Inject(method = "clearStatusEffects", at = @At("HEAD"))
    private void structuresexpanded$keepCurses(CallbackInfoReturnable<Boolean> cir, @Share("curses") LocalRef<List<StatusEffectInstance>> kept) {
        LivingEntity entity = (LivingEntity) (Object) this;
        kept.set(Stream.of(ModEffects.BAD_DEALER, ModEffects.ALEXNOSEDERS_REVENGE, ModEffects.ILLUSIONERS_REVENGE, ModEffects.ROWER, ModEffects.INSOMNIAC, StatusEffects.SPEED)
                .map(entity::getStatusEffect).filter(effect -> effect != null && (effect.getEffectType() != StatusEffects.SPEED || effect.isInfinite())).toList());
    }

    @Inject(method = "clearStatusEffects", at = @At("RETURN"))
    private void structuresexpanded$restoreCurses(CallbackInfoReturnable<Boolean> cir, @Share("curses") LocalRef<List<StatusEffectInstance>> kept) {
        for (StatusEffectInstance curse : kept.get()) {
            ((LivingEntity) (Object) this).setStatusEffect(new StatusEffectInstance(curse), null); // not addStatusEffect: Immunity would shorten it on every milk
        }
    }

    // Frog Legs (Leap): the server sees a player's jump here.
    @Inject(method = "jump", at = @At("HEAD"))
    private void structuresexpanded$frogLegs(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayerEntity player) {
            Leap.jumped(player);
        }
    }

    // Immunity armour shortens harmful effects.
    @ModifyVariable(method = "addStatusEffect(Lnet/minecraft/entity/effect/StatusEffectInstance;Lnet/minecraft/entity/Entity;)Z", at = @At("HEAD"), argsOnly = true)
    private StatusEffectInstance structuresexpanded$immunity(StatusEffectInstance effect, @Local(argsOnly = true) Entity source) {
        return Immunity.shorten((LivingEntity) (Object) this, effect, source);
    }

    // Splash and lingering potions (including instant damage / instant health) don't touch Copperca or bosses.
    @Inject(method = "isAffectedBySplashPotions", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$coppercaIgnoresSplash(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (CoppercaOrbitEvents.isCopperca(entity) || StructureBosses.hasBossImmunities(entity)) {
            cir.setReturnValue(false);
        }
    }

    // Resistance: a boss's hit knocks back through it.
    @WrapOperation(method = "damage", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;takeKnockback(DDD)V"))
    private void structuresexpanded$bossKnockback(LivingEntity instance, double strength, double x, double z, Operation<Void> original,
                                                  @Local(argsOnly = true) DamageSource source) {
        Resistance.knockback(source.getAttacker(), () -> original.call(instance, strength, x, z));
    }

    @ModifyExpressionValue(method = "takeKnockback", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;getAttributeValue(Lnet/minecraft/registry/entry/RegistryEntry;)D"))
    private double structuresexpanded$resistance(double value) {
        LivingEntity entity = (LivingEntity) (Object) this;
        return KNOCKBACK_PROOF.stream().anyMatch(entity.getCommandTags()::contains) ? 1 : Resistance.resistance(entity, value);
    }

    // Never knocked back: mining mobs, the Slime King and his guard, The Withered, Golem, Raverphalas (not Alexnoseder).
    @Unique
    private static final List<String> KNOCKBACK_PROOF = List.of(MiningMobs.TAG, SlimeKingBoss.TAG, SlimeKingBoss.GUARD_TAG, WitheredBoss.TAG, GolemBoss.TAG,
            IllagerCampBosses.RAVERPHALAS_TAG);

    // Phase 3/4 rod arrows hit 1.5x harder.
    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float structuresexpanded$rodArrowDamage(float amount, ServerWorld world, DamageSource source) {
        Entity direct = source.getSource();
        return direct != null && direct.getCommandTags().contains(ArrowTrailEvents.ROD_TAG) ? amount * ROD_DAMAGE_MULTIPLIER : amount;
    }

    // The Illusioner's Pupil hits 1.5x harder, takes double damage while its ice ball is down (and phase 1 stops at half).
    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float structuresexpanded$pupilDamage(float amount, ServerWorld world, DamageSource source) {
        return PupilBoss.damage((LivingEntity) (Object) this, source, PupilBoss.attack(source, amount));
    }

    // The Illusioner: Fire Aspect 1.3x, each phase stops at its end, phase 5 hits by the hands left.
    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float structuresexpanded$illusionerDamage(float amount, ServerWorld world, DamageSource source) {
        return IllusionerBoss.damage((LivingEntity) (Object) this, source, amount);
    }

    // Nature's Followers take double damage from burning arrows and Fire Aspect.
    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float structuresexpanded$naturesFollowersFire(float amount, ServerWorld world, DamageSource source) {
        return NaturesFollowers.damage((LivingEntity) (Object) this, source, amount);
    }

    // Bosses hit harder the more players were online when their fight started.
    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float structuresexpanded$bossScaling(float amount, ServerWorld world, DamageSource source) {
        return BossScaling.damage(source, amount);
    }

    // Freeze: half damage while frozen, so the frozen don't die as fast.
    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float structuresexpanded$frozen(float amount, ServerWorld world, DamageSource source) {
        return ((LivingEntity) (Object) this).hasStatusEffect(ModEffects.FREEZE) ? amount * 0.5F : amount;
    }

    // Support: 10% less damage.
    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float structuresexpanded$support(float amount, ServerWorld world, DamageSource source) {
        return Support.damage((LivingEntity) (Object) this, amount);
    }

    // A shield with Thorns or Poison hits back (only when it really blocked: from behind this is 0, though vanilla's knockback still runs);
    // a thrown axe disables it (ThrownAxes).
    @ModifyExpressionValue(method = "getDamageBlockedAmount", at = @At(value = "INVOKE", target = "Lnet/minecraft/component/type/BlocksAttacksComponent;getDamageReductionAmount(Lnet/minecraft/entity/damage/DamageSource;FD)F"))
    private float structuresexpanded$shieldEnchants(float blocked, @Local(argsOnly = true) ServerWorld world, @Local(argsOnly = true) DamageSource source, @Local ItemStack shield) {
        if (blocked > 0) {
            ShieldEnchants.blocked(world, (LivingEntity) (Object) this, shield, source);
            ThrownAxes.shieldHit(world, (LivingEntity) (Object) this, shield);
        }
        return blocked;
    }

    // Alexnoseder survives his first death with a totem (not /kill or the void).
    @Inject(method = "tryUseDeathProtector", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$alexnosederTotem(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (!source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY) && IllagerCampBosses.tryTotem((LivingEntity) (Object) this)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$protectCopperca(ServerWorld world, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;
        Entity attacker = source.getAttacker();

        // The Withered's skeletons can't be hurt by him either (a stray skull or swing would turn them on him).
        if (WitheredBoss.isHisSkeleton(entity) && attacker != null && WitheredBoss.isWithered(attacker)) {
            cir.setReturnValue(false);
            return;
        }
        // His summoned skeletons can't be hurt by him (stops them turning on him).
        if (entity.getCommandTags().contains(CoppercaMinions.MINION_TAG) && attacker instanceof LivingEntity living && CoppercaOrbitEvents.isCopperca(living)) {
            cir.setReturnValue(false);
            return;
        }
        boolean boss = StructureBosses.hasBossImmunities(entity);
        if (!boss && !CoppercaOrbitEvents.isCopperca(entity)) {
            return;
        }
        // Nether cage piglins waiting for their turn, and bosses whose saved fight is paused (shots from afar), can't be hurt at all (/kill still works).
        if (boss && (NetherCageBosses.isWaiting(entity) || BossSaves.isPaused(entity.getUuid())) && !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            cir.setReturnValue(false);
            return;
        }
        boolean projectile = source.getSource() instanceof ProjectileEntity;
        boolean blocked =
                // Explosions and fireballs never hurt him.
                source.isIn(DamageTypeTags.IS_EXPLOSION) || source.isOf(DamageTypes.FIREBALL) || source.isOf(DamageTypes.UNATTRIBUTED_FIREBALL)
                // Only players (or their projectiles) can hurt him; no-attacker damage (lava, void, /kill) still applies.
                || (attacker != null && !(attacker instanceof PlayerEntity)) || (projectile && !(attacker instanceof PlayerEntity))
                // Copperca's phase 4, Golem, Alexnoseder, half-health Raverphalas: no projectile damage (bosses deflect them, EntityMixin).
                || ((StructureBosses.deflectsProjectiles(entity) || (!boss && CoppercaOrbitEvents.isPhaseFour(entity))) && (projectile || source.isIn(DamageTypeTags.IS_PROJECTILE)));
        // The Illusioner's Pupil and The Illusioner: only melee, and not through a shield or before their fight.
        if (blocked || PupilBoss.blocksDamage(entity, source) || IllusionerBoss.blocksDamage(entity, source)) {
            cir.setReturnValue(false);
            return;
        }
        // Lightning and fireworks never hurt him (and he stops burning); bosses also can't burn (Copperca has Fire Resistance for that).
        if (source.isOf(DamageTypes.LIGHTNING_BOLT) || source.isOf(DamageTypes.FIREWORKS) || (boss && source.isIn(DamageTypeTags.IS_FIRE))) {
            entity.extinguish();
            cir.setReturnValue(false);
            return;
        }
        if (boss) {
            return; // the rest is Copperca's fight
        }
        // Shield up, phase 3 animation or flying home: nothing gets through.
        if (CoppercaOrbitEvents.isInvulnerablePhase(entity)) {
            cir.setReturnValue(false);
            return;
        }
        if (CoppercaOrbitEvents.isShieldBroken(entity)) {
            return;
        }
        // 75%: stop exactly there and raise the shield (a big hit can't skip the phase).
        float shieldHealth = entity.getMaxHealth() * CoppercaOrbitEvents.SHIELD_HEALTH;
        if (entity.getHealth() <= shieldHealth || entity.getHealth() - amount <= shieldHealth) {
            entity.setHealth(shieldHealth);
            CoppercaOrbitEvents.activateShield(world, entity);
            cir.setReturnValue(false);
        }
    }
}
