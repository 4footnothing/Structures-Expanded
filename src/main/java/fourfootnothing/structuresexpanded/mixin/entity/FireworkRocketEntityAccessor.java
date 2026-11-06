package fourfootnothing.structuresexpanded.mixin.entity;

import net.minecraft.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// A rocket's fuse (0: it bursts on its first tick), for Copperca's 75% firework (CoppercaTemple).
@Mixin(FireworkRocketEntity.class)
public interface FireworkRocketEntityAccessor {

    @Accessor("lifeTime")
    void structuresexpanded$setLifeTime(int lifeTime);
}
