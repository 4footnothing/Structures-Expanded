package fourfootnothing.structuresexpanded.mixin.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.CraftingResultInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.screen.ScreenHandlerContext;
import net.minecraft.screen.ForgingScreenHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ForgingScreenHandler.class)
public interface ForgingScreenHandlerAccessor {

    @Accessor("player")
    PlayerEntity structuresexpanded$getPlayer();

    @Accessor("input")
    Inventory structuresexpanded$getInput();

    @Accessor("context")
    ScreenHandlerContext structuresexpanded$getContext();

    @Accessor("output")
    CraftingResultInventory structuresexpanded$getOutput();
}
