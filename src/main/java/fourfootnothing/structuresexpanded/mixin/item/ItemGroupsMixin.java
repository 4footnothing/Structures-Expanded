package fourfootnothing.structuresexpanded.mixin.item;

import fourfootnothing.structuresexpanded.item.CreativeTab;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Priority over Fabric's (1000): runs after it has paged the modded tabs (CreativeTab.place).
@Mixin(value = ItemGroups.class, priority = 1100)
public class ItemGroupsMixin {

    @Inject(method = "updateEntries", at = @At("TAIL"))
    private static void structuresexpanded$besideSpawnEggs(ItemGroup.DisplayContext displayContext, CallbackInfo ci) {
        CreativeTab.place();
    }
}
