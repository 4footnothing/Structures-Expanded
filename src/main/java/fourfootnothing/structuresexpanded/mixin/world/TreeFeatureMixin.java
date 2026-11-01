package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.sugar.Local;
import fourfootnothing.structuresexpanded.block.SparseLeavesBlock;
import fourfootnothing.structuresexpanded.world.StructureClearance;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.gen.feature.TreeFeature;
import net.minecraft.world.gen.feature.TreeFeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

// Worldgen trees don't grow where they would overlap our structures (no more half-cut trees), and sparse leaves stay the lowest block
// of their column: a neighbouring tree that grows in later would otherwise push its leaves in under them.
@Mixin(TreeFeature.class)
public class TreeFeatureMixin {

    private static final int SPARSE_CLEARANCE = 2; // the air the sparse leaf decorators ask for under a sparse block

    // TreeFeature has two generate methods: target the public one that takes the FeatureContext.
    @Inject(method = "generate(Lnet/minecraft/world/gen/feature/util/FeatureContext;)Z", at = @At("HEAD"), cancellable = true)
    private void structuresexpanded$keepClearOfStructures(FeatureContext<TreeFeatureConfig> context, CallbackInfoReturnable<Boolean> cir) {
        if (StructureClearance.blocksTree(context.getWorld(), context.getOrigin())) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "generate(Lnet/minecraft/world/gen/feature/util/FeatureContext;)Z", at = @At("RETURN"))
    private void structuresexpanded$clearSparseAbove(FeatureContext<TreeFeatureConfig> context, CallbackInfoReturnable<Boolean> cir, @Local(ordinal = 2) Set<BlockPos> leaves) {
        if (context.getWorld() instanceof ChunkRegion world) { // not a player's sapling
            for (BlockPos leaf : leaves) {
                for (int up = 1; up <= SPARSE_CLEARANCE; up++) {
                    if (world.getBlockState(leaf.up(up)).getBlock() instanceof SparseLeavesBlock) {
                        world.setBlockState(leaf.up(up), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                    }
                }
            }
        }
    }
}
