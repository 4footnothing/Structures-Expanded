package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.illagercamp.AlexnosederTotemShield;
import fourfootnothing.structuresexpanded.effect.NaturesWrathVines;
import fourfootnothing.structuresexpanded.enchant.Deflection;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ProjectileDeflection;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {

    // Vanilla lets nothing ride a player (their entity type isn't saveable); the Nature's Wrath vine has to.
    @WrapOperation(method = "startRiding(Lnet/minecraft/entity/Entity;Z)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityType;isSaveable()Z"))
    private boolean structuresexpanded$vineRidesPlayers(EntityType<?> type, Operation<Boolean> original) {
        return original.call(type) || ((Entity) (Object) this).getCommandTags().contains(NaturesWrathVines.TAG);
    }

    // Projectiles bounce off (like a breeze): Golem and half-health Raverphalas with a clang, Alexnoseder, Lancaster and Deflection wearers behind a totem.
    @Inject(method = "getProjectileDeflection", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$bossDeflects(ProjectileEntity projectile, CallbackInfoReturnable<ProjectileDeflection> cir) {
        Entity entity = (Entity) (Object) this;
        if (StructureBosses.deflectsProjectiles(entity)) {
            if (entity.getWorld() instanceof ServerWorld world) {
                if (StructureBosses.hasTotemShield(entity)) {
                    AlexnosederTotemShield.block(world, entity, projectile);
                } else {
                    CoppercaDisplays.playSound(world, projectile.getPos(), "minecraft:block.anvil.land", 0.5F, 1.8F);
                }
            }
            cir.setReturnValue(ProjectileDeflection.SIMPLE);
        } else if (entity instanceof PlayerEntity player && Deflection.isWorn(player)) {
            if (player.getWorld() instanceof ServerWorld world) {
                AlexnosederTotemShield.block(world, player, projectile); // same totem as Alexnoseder
            }
            cir.setReturnValue(ProjectileDeflection.SIMPLE);
        }
    }
}
