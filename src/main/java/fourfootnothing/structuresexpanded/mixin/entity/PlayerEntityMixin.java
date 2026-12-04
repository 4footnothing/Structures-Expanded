package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.golem.GolemBoss;
import fourfootnothing.structuresexpanded.enchant.Fireball;
import fourfootnothing.structuresexpanded.naturesfollowers.NaturesFollowers;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import fourfootnothing.structuresexpanded.enchant.AxeThrow;
import fourfootnothing.structuresexpanded.item.BottleOSafety;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {

    // Hitting one of Copperca's orbs: our own hit check replaces the vanilla armor stand hit.
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$coppercaOrbitAttack(Entity target, CallbackInfo ci) {
        PlayerEntity player = (PlayerEntity) (Object) this;
        if (player.getWorld() instanceof ServerWorld world && CoppercaOrbitEvents.handlePlayerAttack(player, target, world)) {
            ci.cancel();
        }
    }

    // Dying: axes in the air break (before the inventory drops, or stays with keepInventory); a Bottle o' Safety takes the experience.
    @Inject(method = "dropInventory", at = @At("HEAD"))
    private void structuresexpanded$thrownAxesBreak(ServerWorld world, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayerEntity player) {
            AxeThrow.onDeath(player);
            BottleOSafety.onDeath(player);
        }
    }

    // Fireball bows / crossbows only take fire charges.
    @Inject(method = "getProjectileType", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$fireballAmmo(ItemStack weapon, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack ammo = Fireball.ammo((PlayerEntity) (Object) this, weapon);
        if (ammo != null) {
            cir.setReturnValue(ammo);
        }
    }

    // The Apple Helmet: everything that uses up hunger comes through here.
    @ModifyVariable(method = "addExhaustion", at = @At("HEAD"), argsOnly = true)
    private float structuresexpanded$appleHelmetHunger(float exhaustion) {
        return NaturesFollowers.exhaustion((PlayerEntity) (Object) this, exhaustion);
    }

    // Golem (punches and thrown dirt/roses) wears armour down 3x as fast.
    @ModifyVariable(method = "damageArmor", at = @At("HEAD"), argsOnly = true)
    private float structuresexpanded$golemArmourWear(float amount, DamageSource source) {
        return source.getAttacker() != null && GolemBoss.isGolem(source.getAttacker()) ? amount * GolemBoss.ARMOUR_WEAR : amount;
    }
}
