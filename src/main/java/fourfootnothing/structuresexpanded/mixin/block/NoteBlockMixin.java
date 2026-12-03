package fourfootnothing.structuresexpanded.mixin.block;

import fourfootnothing.structuresexpanded.advancement.MusicAdvancements;
import net.minecraft.block.BlockState;
import net.minecraft.block.NoteBlock;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A note block really sounding (not muffled by a block on top) when a player plays or tunes it.
@Mixin(NoteBlock.class)
public abstract class NoteBlockMixin {

    @Inject(method = "playNote", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;addSyncedBlockEvent(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;II)V"))
    private void structuresexpanded$played(Entity entity, BlockState state, World world, BlockPos pos, CallbackInfo ci) {
        MusicAdvancements.notePlayed(entity, state.get(NoteBlock.INSTRUMENT));
    }
}
