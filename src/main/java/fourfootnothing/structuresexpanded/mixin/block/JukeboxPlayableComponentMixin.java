package fourfootnothing.structuresexpanded.mixin.block;

import fourfootnothing.structuresexpanded.advancement.MusicAdvancements;
import net.minecraft.block.entity.JukeboxBlockEntity;
import net.minecraft.component.type.JukeboxPlayableComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A player put a disc in a jukebox: its song counts as theirs (MusicAdvancements).
@Mixin(JukeboxPlayableComponent.class)
public abstract class JukeboxPlayableComponentMixin {

    @Inject(method = "tryPlayStack", at = @At("RETURN"))
    private static void structuresexpanded$played(World world, BlockPos pos, ItemStack stack, PlayerEntity player, CallbackInfoReturnable<ActionResult> cir) {
        if (cir.getReturnValue().isAccepted() && player instanceof ServerPlayerEntity server && world.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox) {
            MusicAdvancements.playedBy(jukebox.getManager(), server);
        }
    }
}
