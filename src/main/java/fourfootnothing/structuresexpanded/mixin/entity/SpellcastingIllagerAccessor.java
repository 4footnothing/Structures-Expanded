package fourfootnothing.structuresexpanded.mixin.entity;

import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.mob.SpellcastingIllagerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// The tracked spell id (its Spell enum is protected): clients raise the caster's arms while it isn't 0.
@Mixin(SpellcastingIllagerEntity.class)
public interface SpellcastingIllagerAccessor {

    @Accessor("SPELL")
    static TrackedData<Byte> structuresexpanded$spell() {
        throw new AssertionError();
    }
}
