package fourfootnothing.structuresexpanded.mixin.entity;

import net.minecraft.entity.mob.VexEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// A frozen vex's life stands still while its boss's fight is paused (BossSaves).
@Mixin(VexEntity.class)
public interface VexEntityAccessor {

    @Accessor("alive")
    boolean structuresexpanded$alive();

    @Accessor("lifeTicks")
    int structuresexpanded$lifeTicks();

    @Accessor("lifeTicks")
    void structuresexpanded$setLifeTicks(int ticks);
}
