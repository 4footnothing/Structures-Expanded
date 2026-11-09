package fourfootnothing.structuresexpanded.mixin.entity;

import net.minecraft.entity.projectile.PersistentProjectileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PersistentProjectileEntity.class)
public interface PersistentProjectileAccessor {

    @Accessor("inGroundTime")
    int structuresexpanded$inGroundTime();
}
