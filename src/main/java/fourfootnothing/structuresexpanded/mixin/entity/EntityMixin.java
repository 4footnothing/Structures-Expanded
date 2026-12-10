package fourfootnothing.structuresexpanded.mixin.entity;

import fourfootnothing.structuresexpanded.item.SlimeCrown;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.illagercamp.AlexnosederTotemShield;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBelly;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBoss;
import fourfootnothing.structuresexpanded.enchant.Deflection;
import fourfootnothing.structuresexpanded.enchant.StrongLegs;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import fourfootnothing.structuresexpanded.naturesfollowers.NaturesFollowers;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ProjectileDeflection;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.vehicle.VehicleEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.explosion.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {

    // Fight displays (and the Illusioner's copies) are made again from their fight's saved state (BossSaves): never written with a chunk, so no stale copy comes back.
    @Inject(method = "saveSelfData", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$noFightDisplays(net.minecraft.storage.WriteView view, CallbackInfoReturnable<Boolean> cir) {
        if (CoppercaDisplays.isFightDisplay((Entity) (Object) this) || IllusionerBoss.isCopy((Entity) (Object) this) || CoppercaOrbitEvents.isOrb((Entity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    // A frozen player (Freeze) can't turn.
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$frozenView(double cursorDeltaX, double cursorDeltaY, CallbackInfo ci) {
        if ((Object) this instanceof PlayerEntity player && player.hasStatusEffect(ModEffects.FREEZE)) {
            ci.cancel();
        }
    }

    @Shadow
    protected Vec3d movementMultiplier;

    // Strong Legs: cobwebs, sweet berry bushes and powder snow don't slow the wearer (still a landing: falls into a web stay harmless).
    @Inject(method = "slowMovement", at = @At("TAIL"))
    private void structuresexpanded$strongLegs(BlockState state, Vec3d multiplier, CallbackInfo ci) {
        if (StrongLegs.isWorn((Entity) (Object) this)) {
            movementMultiplier = Vec3d.ZERO;
        }
    }

    // Slime blocks neither bounce nor slow the Slime King and his guard (as if sneaking).
    @ModifyReturnValue(method = "bypassesLandingEffects", at = @At("RETURN"))
    private boolean structuresexpanded$kingLands(boolean bypass) {
        return bypass || SlimeKingBoss.isGuardOrKing((Entity) (Object) this);
    }

    @ModifyReturnValue(method = "bypassesSteppingEffects", at = @At("RETURN"))
    private boolean structuresexpanded$kingSteps(boolean bypass) {
        return bypass || SlimeKingBoss.isGuardOrKing((Entity) (Object) this);
    }

    // Vanilla lets nothing ride a player (their entity type isn't saved); a helmet's crown may.
    @ModifyExpressionValue(method = "startRiding(Lnet/minecraft/entity/Entity;Z)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityType;isSaveable()Z"))
    private boolean structuresexpanded$crownRidesPlayer(boolean saveable) {
        return saveable || ((Entity) (Object) this).getCommandTags().contains(NaturesFollowers.CROWN_TAG);
    }

    // Bosses can't be pushed into a boat or minecart (vanilla picks up any mob that fits).
    @Inject(method = "canStartRiding", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$noBossVehicles(Entity vehicle, CallbackInfoReturnable<Boolean> cir) {
        if (vehicle instanceof VehicleEntity && StructureBosses.isAnyBoss((Entity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    // Explosions don't push bosses either: blasted off their airship or into a wall, the fall / suffocation hurt them.
    @Inject(method = "isImmuneToExplosion", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$bossesStayPut(Explosion explosion, CallbackInfoReturnable<Boolean> cir) {
        if (StructureBosses.isAnyBoss((Entity) (Object) this)) {
            cir.setReturnValue(true);
        }
    }

    // The Slime King's Guard swallows projectiles (SlimeKingBelly). Projectiles bounce off (like a breeze): Golem and half-health Raverphalas with a clang,
    // Alexnoseder, Lancaster and Deflection wearers behind a totem (not Copperca's arrows).
    @Inject(method = "getProjectileDeflection", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$bossDeflects(ProjectileEntity projectile, CallbackInfoReturnable<ProjectileDeflection> cir) {
        Entity entity = (Entity) (Object) this;
        if (entity instanceof SlimeEntity guard && SlimeKingBoss.isGuard(guard) && guard.getWorld() instanceof ServerWorld world) {
            SlimeKingBelly.swallow(world, guard, projectile); // gone into his belly: nothing left to hit or bounce
            cir.setReturnValue(ProjectileDeflection.SIMPLE);
        } else if (SlimeCrown.absorbs(entity, projectile)) {
            if (entity.getWorld() instanceof ServerWorld world) {
                SlimeCrown.absorb(world, (PlayerEntity) entity, projectile);
            }
            cir.setReturnValue(ProjectileDeflection.SIMPLE);
        } else if (StructureBosses.deflectsProjectiles(entity)) {
            if (entity.getWorld() instanceof ServerWorld world) {
                if (StructureBosses.hasTotemShield(entity)) {
                    AlexnosederTotemShield.block(world, entity, projectile);
                } else {
                    CoppercaDisplays.playSound(world, projectile.getPos(), "minecraft:block.anvil.land", 0.5F, 1.8F);
                }
            }
            cir.setReturnValue(ProjectileDeflection.SIMPLE);
        } else if (entity instanceof PlayerEntity player && Deflection.isWorn(player)
                && !(projectile.getOwner() instanceof LivingEntity owner && CoppercaOrbitEvents.isCopperca(owner))) {
            if (player.getWorld() instanceof ServerWorld world) {
                AlexnosederTotemShield.block(world, player, projectile); // same totem as Alexnoseder
                player.getEquippedStack(EquipmentSlot.CHEST).damage(1, player, EquipmentSlot.CHEST); // 1 durability a bounce (the Slime Crown, checked first, takes it instead)
            }
            cir.setReturnValue(ProjectileDeflection.SIMPLE);
        }
    }
}
