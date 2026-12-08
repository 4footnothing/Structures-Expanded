package fourfootnothing.structuresexpanded.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import fourfootnothing.structuresexpanded.enchant.Fireball;
import fourfootnothing.structuresexpanded.enchant.NoGravity;
import fourfootnothing.structuresexpanded.enchant.Resistance;
import fourfootnothing.structuresexpanded.item.CoppercaBow;
import fourfootnothing.structuresexpanded.item.GoldenArrow;
import fourfootnothing.structuresexpanded.item.GoldenGenesis;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PersistentProjectileEntity.class)
public abstract class PersistentProjectileEntityMixin implements GoldenArrow {

    @Unique
    private static final TrackedData<Boolean> GOLDEN = DataTracker.registerData(PersistentProjectileEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    @Unique
    private static final String GOLDEN_KEY = "structuresexpanded:golden";

    // Shot from Golden Genesis (GoldenArrow): tracked, so the client draws it golden.
    @Inject(method = "initDataTracker", at = @At("TAIL"))
    private void structuresexpanded$trackGolden(DataTracker.Builder builder, CallbackInfo ci) {
        builder.add(GOLDEN, false);
    }

    @Inject(method = "<init>(Lnet/minecraft/entity/EntityType;DDDLnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;)V", at = @At("TAIL"))
    private void structuresexpanded$markGolden(EntityType<?> type, double x, double y, double z, World world, ItemStack stack, @Nullable ItemStack weapon, CallbackInfo ci) {
        ((Entity) (Object) this).getDataTracker().set(GOLDEN, GoldenGenesis.is(weapon));
    }

    @Inject(method = "writeCustomData", at = @At("TAIL"))
    private void structuresexpanded$saveGolden(WriteView view, CallbackInfo ci) {
        if (structuresexpanded$isGolden()) {
            view.putBoolean(GOLDEN_KEY, true);
        }
    }

    @Inject(method = "readCustomData", at = @At("TAIL"))
    private void structuresexpanded$loadGolden(ReadView view, CallbackInfo ci) {
        ((Entity) (Object) this).getDataTracker().set(GOLDEN, view.getBoolean(GOLDEN_KEY, false));
    }

    @Override
    public boolean structuresexpanded$isGolden() {
        return ((Entity) (Object) this).getDataTracker().get(GOLDEN);
    }

    // The Bow Of Copperca's built-in Punch V on a full charge.
    @ModifyExpressionValue(method = "knockback", at = @At(value = "INVOKE", target = "Lnet/minecraft/enchantment/EnchantmentHelper;modifyKnockback(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/damage/DamageSource;F)F"))
    private float structuresexpanded$coppercaBow(float knockback) {
        return CoppercaBow.knockback((PersistentProjectileEntity) (Object) this, knockback);
    }

    // A boss's arrows (Copperca's Punch) knock back through Resistance.
    @ModifyExpressionValue(method = "knockback", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;getAttributeValue(Lnet/minecraft/registry/entry/RegistryEntry;)D"))
    private double structuresexpanded$bossPunch(double value, @Local(argsOnly = true) LivingEntity target) {
        return Resistance.isBoss(((PersistentProjectileEntity) (Object) this).getOwner()) ? Resistance.withoutResistance(target, value) : value;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void structuresexpanded$noGravity(CallbackInfo ci) {
        NoGravity.tick((PersistentProjectileEntity) (Object) this);
    }

    // Fireball arrows explode on whatever they hit (after the arrow's own hit).
    @Inject(method = "onEntityHit", at = @At("RETURN"))
    private void structuresexpanded$fireballEntity(EntityHitResult hit, CallbackInfo ci) {
        Fireball.explode((PersistentProjectileEntity) (Object) this);
    }

    @Inject(method = "onBlockHit", at = @At("RETURN"))
    private void structuresexpanded$fireballBlock(BlockHitResult hit, CallbackInfo ci) {
        Fireball.explode((PersistentProjectileEntity) (Object) this);
    }
}
