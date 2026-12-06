package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.item.SlimeCrown;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.boss.StructureBossDrops;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaCrew;
import fourfootnothing.structuresexpanded.enchant.Resistance;
import fourfootnothing.structuresexpanded.boss.illagercamp.AlexnosederBlade;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import fourfootnothing.structuresexpanded.shield.MobShields;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobEntity.class)
public abstract class MobEntityMixin {

    // Frozen (Freeze): no AI at all, so it can't even turn its head (Frozen holds it in place).
    @Inject(method = "tickNewAi", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$frozen(CallbackInfo ci) {
        if (((MobEntity) (Object) this).hasStatusEffect(ModEffects.FREEZE)) {
            ci.cancel();
        }
    }

    // Structure bosses drop their own loot instead of the vanilla loot table.
    @Inject(method = "dropLoot", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$bossLoot(ServerWorld world, DamageSource source, boolean causedByPlayer, CallbackInfo ci) {
        if (StructureBossDrops.drop(world, (MobEntity) (Object) this)) {
            ci.cancel();
        }
    }

    // The illager airship's own pillagers and vindicators drop their loot table twice (their axe / crossbow comes from dropEquipment, once).
    @WrapMethod(method = "dropLoot")
    private void structuresexpanded$airshipCrewLoot(ServerWorld world, DamageSource source, boolean causedByPlayer, Operation<Void> original) {
        original.call(world, source, causedByPlayer);
        if (IllagossaCrew.doublesLoot((MobEntity) (Object) this)) {
            original.call(world, source, causedByPlayer);
        }
    }

    // Resistance: a boss's extra attack knockback goes through it.
    @WrapOperation(method = "tryAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;takeKnockback(DDD)V"))
    private void structuresexpanded$bossAttackKnockback(LivingEntity target, double strength, double x, double z, Operation<Void> original) {
        Resistance.knockback((MobEntity) (Object) this, () -> original.call(target, strength, x, z));
    }

    // A shield mob lowers its shield to swing (MobShields).
    @Inject(method = "tryAttack", at = @At("HEAD"))
    private void structuresexpanded$lowerShield(ServerWorld world, Entity target, CallbackInfoReturnable<Boolean> cir) {
        MobShields.swing((MobEntity) (Object) this);
    }

    // No lead on a boss (of them only the Golem, an iron golem, takes one in vanilla).
    @Inject(method = "canBeLeashed", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$noBossLeads(CallbackInfoReturnable<Boolean> cir) {
        if (StructureBosses.isAnyBoss((MobEntity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    // A scout party (members, wolves, strays) never goes after itself; Alexnoseder's army spares a player carrying his blade, slimes one in the Slime Crown.
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$scoutPeace(LivingEntity target, CallbackInfo ci) {
        if (ScoutParties.sameParty((MobEntity) (Object) this, target) || AlexnosederBlade.spares((MobEntity) (Object) this, target)
                || SlimeCrown.spares((MobEntity) (Object) this, target)) {
            ci.cancel();
        }
    }
}
