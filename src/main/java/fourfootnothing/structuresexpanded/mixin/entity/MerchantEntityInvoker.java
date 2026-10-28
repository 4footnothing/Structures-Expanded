package fourfootnothing.structuresexpanded.mixin.entity;

import net.minecraft.entity.passive.MerchantEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// Rolls a merchant's trades the vanilla way (Lancaster gets fresh wandering trader trades instead of the template's).
@Mixin(MerchantEntity.class)
public interface MerchantEntityInvoker {

    @Invoker("fillRecipes")
    void structuresexpanded$fillRecipes();
}
