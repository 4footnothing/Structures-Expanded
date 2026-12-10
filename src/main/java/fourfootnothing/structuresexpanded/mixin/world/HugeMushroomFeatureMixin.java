package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.block.SparseLeavesBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.StructureWorldAccess;
import fourfootnothing.structuresexpanded.world.StructureClearance;
import net.minecraft.world.gen.feature.HugeMushroomFeature;
import net.minecraft.world.gen.feature.HugeMushroomFeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HugeMushroomFeature.class)
public class HugeMushroomFeatureMixin {

    // Dark forest huge mushrooms don't grow into our structures (only worldgen: bone meal still works).
    @Inject(method = "generate", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$keepClear(FeatureContext<HugeMushroomFeatureConfig> context, CallbackInfoReturnable<Boolean> cir) {
        if (StructureClearance.blocksFeature(context.getWorld(), context.getOrigin(), 4, 14)) {
            cir.setReturnValue(false);
        }
    }

    // The cap takes the place of leaves sparse leaves hung from: drop those (worldgen sends no block updates).
    @Inject(method = "generate", at = @At("RETURN"))
    private void structuresexpanded$dropSparseLeaves(FeatureContext<HugeMushroomFeatureConfig> context, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) {
            return;
        }
        StructureWorldAccess world = context.getWorld();
        int reach = context.getConfig().foliageRadius + 1;
        for (BlockPos pos : BlockPos.iterate(context.getOrigin().add(-reach, 0, -reach), context.getOrigin().add(reach, 14, reach))) {
            BlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof SparseLeavesBlock && !state.canPlaceAt(world, pos)) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
            }
        }
    }
}
