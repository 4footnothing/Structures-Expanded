package fourfootnothing.structuresexpanded.block;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCollisionHandler;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;

import java.util.Map;
import java.util.WeakHashMap;

// Hangs under leaves and wood (tag sparse_leaves_supports) whose underside is a full face, so trees dip down a bit more.
// Five faces, open at the bottom, nothing to bump into, but it rustles like a climbed vine as you pass. Not a LeavesBlock: it can't decay
// by itself, it falls with whatever holds it. Placing one on another of its kind makes the full leaves, which craft into two.
public class SparseLeavesBlock extends Block {

    private static final TagKey<Block> SUPPORTS = TagKey.of(RegistryKeys.BLOCK, Structuresexpanded.id("sparse_leaves_supports"));
    private static final float STEP_VOLUME = 0.15F; // vanilla's for footsteps
    // The step (whole distanceTraveled, vanilla's own rhythm) each entity last rustled on. A map per side: client and integrated server entities equal each other by id.
    private static final Map<Entity, Integer> CLIENT_STEPS = new WeakHashMap<>(), SERVER_STEPS = new WeakHashMap<>();

    private final Block leaves;

    public SparseLeavesBlock(Block leaves, Settings settings) {
        super(settings);
        this.leaves = leaves;
    }

    @Override
    protected boolean canReplace(BlockState state, ItemPlacementContext context) {
        return context.getStack().isOf(asItem());
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        return context.getWorld().getBlockState(context.getBlockPos()).isOf(this) ? leaves.getPlacementState(context) : super.getPlacementState(context);
    }

    @Override
    protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity, EntityCollisionHandler handler) {
        Integer step = (int) entity.distanceTraveled;
        if (!step.equals((world.isClient ? CLIENT_STEPS : SERVER_STEPS).put(entity, step))) {
            entity.playSound(SoundEvents.BLOCK_VINE_STEP, STEP_VOLUME, 1);
        }
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        BlockPos above = pos.up();
        BlockState holder = world.getBlockState(above);
        return holder.isIn(BlockTags.LEAVES) || (holder.isIn(SUPPORTS) && holder.isSideSolidFullSquare(world, above, Direction.DOWN)); // leaves report no solid sides
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction direction,
                                                   BlockPos neighborPos, BlockState neighborState, Random random) {
        return direction == Direction.UP && !canPlaceAt(state, world, pos) ? Blocks.AIR.getDefaultState() : state;
    }
}
